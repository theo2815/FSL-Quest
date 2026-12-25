"""Judge held-out signers' tries and report each sign's rates against the NFR-10 and NFR-11 gates (RG-1; F-442, F-449).

Usage: python -X utf8 ml/evaluate_field.py <manifest.json> [checker.json]   (the checker defaults to shared/models/checker.json)

The manifest is a private JSON list of rows, one per try:
  signerKey, sourceGroup (one original capture, its aliases and re-encodes included), takeId, intervalMs [start, end] in
  that capture, digest (SHA-256 of digest() below), split (fit | calibration | test), device, requestedSign,
  performedSign (a sign, partial or idle), intent (correct | wrong, as the study tally), recordingRef (a recording file
  in the manifest's folder, in the recorder's shape; its sign, when present, is the requested or the performed sign).
Every take the checker was built from is listed as a fit row, so a copy of it in the test split is caught. Re-encoded
or clipped aliases are given one sourceGroup by hand before splits are made; an unresolved alias is left out. Keys are
compared without case or outer spaces ("S1 " is s1).
Integrity (any fault stops the run): every field right, a correct try performs the asked sign and a wrong try does not,
each signer and each sourceGroup in one split only, no two rows with the same content, no overlapping extractions of
one sourceGroup, every digest matching its recording.
The test split is judged with judge.py and counted as the study tally (matched, notMatched, cantSee; FR-129). A rate
is shown with its denominator, rounded down. A wrong try that the camera could not see is not a reject (F-449). A sign
and intent with fewer than MIN_TRIES tries or MIN_SIGNERS signers is insufficient data. A sign is eligible only when
both intents meet the gate, every signer on every device gave both correct and wrong tries (else the cell is
incomplete), and its wrong tries hold a look-alike its checker entry lists, a partial sign and an idle hand (NFR-11).
Only counts leave: no signer, source, take, file name, digest, device name or point is printed, and the signer and
device ranges are hidden below MIN_SIGNERS signers (a device counts only when that many used it). Integrity runs before
any judging. One recording is held in memory at a time.
"""
import hashlib
import json
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from build_checker import LETTERS, MAX_BYTES, good_frame, is_num, validate  # noqa: E402
from judge import entries_of, judge, load_numbers  # noqa: E402

SPLITS = ('fit', 'calibration', 'test')
INTENTS = ('correct', 'wrong')
NOT_SIGNS = ('partial', 'idle')
MIX = ('look-alike', 'partial', 'idle')  # NFR-11's wrong-on-purpose tries
TEXT_FIELDS = ('signerKey', 'sourceGroup', 'takeId', 'device', 'recordingRef')
GATE, MIN_TRIES, MIN_SIGNERS = 0.8, 30, 5  # NFR-10, NFR-11: 80% of at least 30 tries by 5 or more unseen signers
REASONS = ('no-hand', 'partly-out', 'too-dark', 'too-far')
TALLY = {'matched': 'matched', 'not-matched': 'notMatched', 'cant-see': 'cantSee'}


def key(text):
    return text.strip().casefold()


def digest(frames):
    """SHA-256 of the frames' numbers only (no file name, claim, take or fps), so a renamed copy gives the same text."""
    def frame(f):
        out = {'t': float(f['t']), 'light': float(f['light']),
               'hands': [{'side': h['side'], 'points': [[float(x) for x in p] for p in h['points']]} for h in f['hands']]}
        if 'aspect' in f:
            out['aspect'] = float(f['aspect'])
        return out
    text = json.dumps([frame(f) for f in frames], sort_keys=True, separators=(',', ':'))
    return hashlib.sha256(text.encode('utf-8')).hexdigest()


def right_fields(row):
    try:
        iv = row.get('intervalMs')
        performed, requested = row.get('performedSign'), row.get('requestedSign')
        return (all(isinstance(row.get(k), str) and row[k].strip() for k in TEXT_FIELDS)
                and isinstance(iv, list) and len(iv) == 2 and all(map(is_num, iv)) and 0 <= iv[0] < iv[1]
                and isinstance(row.get('digest'), str) and row.get('split') in SPLITS and requested in LETTERS
                and (performed in LETTERS or performed in NOT_SIGNS) and row.get('intent') in INTENTS
                and (performed == requested) == (row['intent'] == 'correct'))
    except (AttributeError, OverflowError, TypeError):  # not a dict; an integer too big for a float
        return False


def digests_of(frames):
    """Each recording's digest, None when unreadable; frames may be a generator, so one recording is held at a time."""
    return [None if f is None else digest(f) for f in frames]


def answers_of(rows, frames, checker, n):
    """The judge's answer for each test try the checker has, else None; only for rows that passed integrity(). A
    recording read again must still have its checked digest."""
    answers = []
    for row, f in zip(rows, frames):
        if row['split'] != 'test' or row['requestedSign'] not in checker:
            answers.append(None)
        elif f is None or digest(f) != row['digest']:
            raise ValueError('a recording changed during the run')
        else:
            answers.append(judge(checker[row['requestedSign']], f, n, checker))
    return answers


def integrity(rows, digests):
    """FAIL lines (counts only) for a manifest whose rows go with digests (None when the recording is unreadable)."""
    faults = Counter()
    good = []
    for row, d in zip(rows, digests):
        if not isinstance(row, dict) or not (isinstance(row.get('signerKey'), str) and row['signerKey'].strip()):
            faults['row with a missing or blank signerKey'] += 1
        elif d is None:
            faults['row whose recording cannot be read or names another sign'] += 1
        elif not right_fields(row):
            faults['row with a missing or wrong field'] += 1
        elif row['digest'] != d:
            faults['row whose digest does not match its recording'] += 1
        else:
            good.append(row)
    for field, what in (('signerKey', 'signer'), ('sourceGroup', 'sourceGroup')):
        splits = defaultdict(set)
        for row in good:
            splits[key(row[field])].add(row['split'])
        faults['%s in more than one split' % what] += sum(len(s) > 1 for s in splits.values())
    seen = Counter(row['digest'] for row in good)
    faults['row repeating the content of another row (a renamed copy)'] += sum(c - 1 for c in seen.values())
    groups = defaultdict(list)
    for row in good:
        groups[key(row['sourceGroup'])].append(row['intervalMs'])
    for spans in groups.values():
        spans.sort()
        faults['row overlapping another extraction of its sourceGroup'] += sum(b[0] < a[1] for a, b in zip(spans, spans[1:]))
    return ['FAIL %d %s' % (c, what) if c == 1 else 'FAIL %d %ss %s' % (c, *what.split(' ', 1))
            for what, c in faults.items() if c]


def tally(rows, answers, checker):
    """Counts of the test split per (sign, intent, device, signer); the wrong tries per (asked, performed); the kinds of
    wrong try per sign (a letter counts as look-alike only when the sign's checker entry lists it); split sizes."""
    cells = defaultdict(Counter)
    confusion = defaultdict(Counter)
    mix = defaultdict(set)
    for row, a in zip(rows, answers):
        if row['split'] != 'test':
            continue
        sign = row['requestedSign']
        cell = cells[(sign, row['intent'], key(row['device']), key(row['signerKey']))]
        if a is None:
            cell['noEntry'] += 1
            continue
        cell[TALLY[a['kind']]] += 1
        if a['kind'] == 'cant-see':
            cell[a['reason']] += 1
        if row['intent'] == 'wrong':
            performed = row['performedSign']
            confusion[(sign, performed)][TALLY[a['kind']]] += 1
            mix[sign].add('look-alike' if performed in checker[sign]['lookAlikes'] else performed)
    sizes = Counter(row['split'] for row in rows)
    signers = len({key(row['signerKey']) for row in rows if row['split'] == 'test'})
    return cells, confusion, mix, sizes, signers, sorted(set(checker) | {k[0] for k in cells})


def pct(part, whole):
    return 100 * part // whole  # rounded down, so 79.5% never prints as 80%


def tries_of(c):
    return c['matched'] + c['notMatched'] + c['cantSee']


def report(cells, confusion, mix, sizes, signers, signs):
    good_key = {'correct': 'matched', 'wrong': 'notMatched'}  # a cantSee is neither an accept nor a reject
    lines = ['rows: %s; test signers %d' % (', '.join('%s %d' % (s, sizes[s]) for s in SPLITS), signers)]
    eligible = []
    for sign in signs:
        mine = {k: c for k, c in cells.items() if k[0] == sign}
        if any(c['noEntry'] for c in mine.values()):
            lines.append('%s: no checker entry; not eligible' % sign)
            continue
        meets = 0
        for intent in INTENTS:
            per_signer, per_device, total = defaultdict(Counter), defaultdict(Counter), Counter()
            device_signers = defaultdict(set)
            for (_, i, device, signer), c in mine.items():
                if i == intent:
                    per_signer[signer].update(c)
                    per_device[device].update(c)
                    device_signers[device].add(signer)
                    total.update(c)
            tries, word, good = tries_of(total), 'accept' if intent == 'correct' else 'reject', good_key[intent]
            if not tries:
                lines.append('%s %s %s - (0/0) signers 0 insufficient data' % (sign, intent, word))
                continue
            if tries < MIN_TRIES or len(per_signer) < MIN_SIGNERS:
                verdict = 'insufficient data'
            elif total[good] < GATE * tries:
                verdict = 'below gate'
            else:
                verdict, meets = 'meets gate', meets + 1

            def span(groups):  # '-' below MIN_SIGNERS signers, so no one person's rate can be read
                r = [pct(c[good], tries_of(c)) for c in groups.values()]
                return '%d-%d%%' % (min(r), max(r)) if r and len(per_signer) >= MIN_SIGNERS else '-'
            shared = {d: c for d, c in per_device.items() if len(device_signers[d]) >= MIN_SIGNERS}
            lines.append('%s %s %s %d%% (%d/%d) signers %d range %s devices %s cantSee %d %s'
                         % (sign, intent, word, pct(total[good], tries), total[good], tries, len(per_signer),
                            span(per_signer), span(shared), total['cantSee'], verdict))
        units = defaultdict(set)
        for (_, intent, device, signer) in mine:
            units[(device, signer)].add(intent)
        incomplete = sum(len(i) < len(INTENTS) for i in units.values())
        if incomplete:
            lines.append('%s: not eligible: incomplete cells %d (a signer on a device with only correct or only wrong '
                         'tries)' % (sign, incomplete))
        lacking = [m for m in MIX if m not in mix[sign]]
        if mix[sign] and lacking:
            lines.append('%s: not eligible: wrong tries lack %s (NFR-11 mix)' % (sign, ', '.join(lacking)))
        if meets == len(INTENTS) and not incomplete and not lacking:
            eligible.append(sign)
    for (sign, performed), c in sorted(confusion.items()):
        lines.append('confusion: asked %s, signed %s: %d tries, %d matched, %d notMatched, %d cantSee'
                     % (sign, performed, tries_of(c), c['matched'], c['notMatched'], c['cantSee']))
    seen = sum(cells.values(), Counter())
    lines.append('visibility failures: ' + ', '.join('%s %d' % (r, seen[r]) for r in REASONS))
    lines.append('eligible: ' + (', '.join(eligible) or 'none'))
    lines.append('gate: %d%% of at least %d tries by %d or more test signers, for correct and wrong tries (NFR-10, NFR-11)'
                 % (100 * GATE, MIN_TRIES, MIN_SIGNERS))
    return lines


def read_json(path):
    if path.stat().st_size > MAX_BYTES:
        raise ValueError('over %d bytes' % MAX_BYTES)
    return json.loads(path.read_text('utf-8'))


def read_frames(folder, row):
    """A row's recording frames, or None: outside the manifest's folder, unreadable, another sign, or not frames of 21
    points."""
    try:
        path = (folder / row['recordingRef']).resolve()
        if not path.is_relative_to(folder):
            return None
        d = read_json(path)
        frames = d.get('frames')
        if d.get('sign', row.get('requestedSign')) not in (row.get('requestedSign'), row.get('performedSign')):
            return None
        return frames if isinstance(frames, list) and frames and all(map(good_frame, frames)) else None
    except (OSError, ValueError, TypeError, KeyError, AttributeError, OverflowError, RecursionError):
        return None


def main(argv):
    if len(argv) not in (1, 2):
        print(__doc__.split('\n\n')[1])
        return 2
    manifest = Path(argv[0]).resolve()
    checker_path = Path(argv[1]) if len(argv) == 2 else HERE.parent / 'shared/models/checker.json'
    try:
        rows = read_json(manifest)
        checker = read_json(checker_path)
    except (OSError, ValueError, RecursionError) as e:
        # an OSError's text holds the path, so only its kind is printed
        print('FAIL the manifest or the checker: %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        return 1
    try:
        bad = validate(checker) if isinstance(checker, dict) else ['shape']
    except (KeyError, AttributeError, TypeError):
        bad = ['shape']
    if not isinstance(rows, list) or not rows or bad:
        print('FAIL the manifest is not a list of rows, or the checker is not a checker.json')
        return 1
    entries = entries_of(checker)
    frames = (read_frames(manifest.parent, r) if isinstance(r, dict) and isinstance(r.get('recordingRef'), str) else None
              for r in rows)
    faults = integrity(rows, digests_of(frames))
    if faults:
        print('\n'.join(faults))
        return 1
    test_frames = (read_frames(manifest.parent, r) if r['split'] == 'test' else None for r in rows)  # read again, one at a time
    try:
        answers = answers_of(rows, test_frames, entries, load_numbers())
    except ValueError as e:  # a changed recording, or judge.py naming a look-alike the checker lacks (a public sign)
        print('FAIL %s' % e)
        return 1
    print('\n'.join(report(*tally(rows, answers, entries))))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
