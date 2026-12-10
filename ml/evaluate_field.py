"""Judge held-out signers' tries and report each sign's rates against the NFR-10 and NFR-11 gates (RG-1; F-442, F-449).

Usage: python -X utf8 ml/evaluate_field.py <manifest.json> [checker.json]   (the checker defaults to shared/models/checker.json)

The manifest is a private JSON list of rows, one per try:
  signerKey, sourceGroup (one original capture, its aliases and re-encodes included), takeId, intervalMs [start, end] in
  that capture, digest (SHA-256 of digest() below), split (fit | calibration | test), device, requestedSign,
  performedSign (a sign, partial or idle), intent (correct | wrong, as the study tally), recordingRef (a recording file
  in the manifest's folder, in the recorder's shape; only its frames are read).
Re-encoded or clipped aliases are given one sourceGroup by hand before splits are made; an unresolved alias is left out.
Integrity (any fault stops the run): every field right, a correct try performs the asked sign and a wrong try does not,
each signer and each sourceGroup in one split only, no two rows with the same content, no overlapping extractions of
one sourceGroup, every digest matching its recording.
The test split is judged with judge.py and counted as the study tally (matched, notMatched, cantSee; FR-129). A rate
is shown with its denominator. A wrong try that the camera could not see is not a reject (F-449). A sign and intent
with fewer than MIN_TRIES tries or MIN_SIGNERS signers is insufficient data; a sign is eligible only when both of its
intents meet the gate.
Only counts leave: no signer, source, take, file name, digest or point is printed. Device names are not printed either.
"""
import hashlib
import json
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from build_checker import LETTERS, MAX_BYTES, good_frame, is_num, validate  # noqa: E402
from judge import judge, load_numbers  # noqa: E402

SPLITS = ('fit', 'calibration', 'test')
INTENTS = ('correct', 'wrong')
NOT_SIGNS = ('partial', 'idle')
TEXT_FIELDS = ('signerKey', 'sourceGroup', 'takeId', 'device', 'recordingRef')
GATE, MIN_TRIES, MIN_SIGNERS = 0.8, 30, 5  # NFR-10, NFR-11: 80% of at least 30 tries by 5 or more unseen signers
REASONS = ('no-hand', 'partly-out', 'too-dark', 'too-far')
TALLY = {'matched': 'matched', 'not-matched': 'notMatched', 'cant-see': 'cantSee'}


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
    if not isinstance(row, dict):
        return False
    iv = row.get('intervalMs')
    performed, requested = row.get('performedSign'), row.get('requestedSign')
    return (all(isinstance(row.get(k), str) and row[k].strip() for k in TEXT_FIELDS)
            and isinstance(iv, list) and len(iv) == 2 and all(map(is_num, iv)) and 0 <= iv[0] < iv[1]
            and isinstance(row.get('digest'), str) and row.get('split') in SPLITS and requested in LETTERS
            and (performed in LETTERS or performed in NOT_SIGNS) and row.get('intent') in INTENTS
            and (performed == requested) == (row['intent'] == 'correct'))


def integrity(rows, frames):
    """FAIL lines (counts only) for a manifest whose rows go with frames (one list per row, None when unreadable)."""
    faults = Counter()
    good = []
    for row, f in zip(rows, frames):
        if not isinstance(row, dict) or not (isinstance(row.get('signerKey'), str) and row['signerKey'].strip()):
            faults['row with a missing or blank signerKey'] += 1
        elif f is None:
            faults['row whose recording cannot be read'] += 1
        elif not right_fields(row):
            faults['row with a missing or wrong field'] += 1
        elif row['digest'] != digest(f):
            faults['row whose digest does not match its recording'] += 1
        else:
            good.append(row)
    for key, what in (('signerKey', 'signer'), ('sourceGroup', 'sourceGroup')):
        splits = defaultdict(set)
        for row in good:
            splits[row[key]].add(row['split'])
        faults['%s in more than one split' % what] += sum(len(s) > 1 for s in splits.values())
    seen = Counter(row['digest'] for row in good)
    faults['row repeating the content of another row (a renamed copy)'] += sum(c - 1 for c in seen.values())
    groups = defaultdict(list)
    for row in good:
        groups[row['sourceGroup']].append(row['intervalMs'])
    for spans in groups.values():
        spans.sort()
        faults['row overlapping another extraction of its sourceGroup'] += sum(b[0] < a[1] for a, b in zip(spans, spans[1:]))
    return ['FAIL %d %s' % (c, what) if c == 1 else 'FAIL %d %ss %s' % (c, *what.split(' ', 1))
            for what, c in faults.items() if c]


def tally(rows, frames, checker, n):
    """Counts of the test split per (sign, intent, device, signer); the wrong tries per (asked, performed); split sizes."""
    cells = defaultdict(Counter)
    confusion = defaultdict(Counter)
    for row, f in zip(rows, frames):
        if row['split'] != 'test':
            continue
        sign = row['requestedSign']
        key = (sign, row['intent'], row['device'], row['signerKey'])
        if sign not in checker:
            cells[key]['noEntry'] += 1
            continue
        verdict = judge(checker[sign], f, n, checker)
        cells[key][TALLY[verdict['kind']]] += 1
        if verdict['kind'] == 'cant-see':
            cells[key][verdict['reason']] += 1
        if row['intent'] == 'wrong':
            confusion[(sign, row['performedSign'])][TALLY[verdict['kind']]] += 1
    sizes = Counter(row['split'] for row in rows)
    signers = len({row['signerKey'] for row in rows if row['split'] == 'test'})
    return cells, confusion, sizes, signers


def pct(part, whole):
    return round(100 * part / whole)


def report(cells, confusion, sizes, signers):
    good_key = {'correct': 'matched', 'wrong': 'notMatched'}  # a cantSee is neither an accept nor a reject
    lines = ['rows: %s; test signers %d' % (', '.join('%s %d' % (s, sizes[s]) for s in SPLITS), signers)]
    eligible = []
    for sign in sorted({k[0] for k in cells}):
        mine = {k: c for k, c in cells.items() if k[0] == sign}
        if any(c['noEntry'] for c in mine.values()):
            lines.append('%s: no checker entry; not eligible' % sign)
            continue
        meets = 0
        for intent in INTENTS:
            per_signer, per_device, total = defaultdict(Counter), defaultdict(Counter), Counter()
            for (_, i, device, signer), c in mine.items():
                if i == intent:
                    per_signer[signer].update(c)
                    per_device[device].update(c)
                    total.update(c)
            tries = total['matched'] + total['notMatched'] + total['cantSee']
            word = 'accept' if intent == 'correct' else 'reject'
            if not tries:
                lines.append('%s %s %s - (0/0) signers 0 insufficient data' % (sign, intent, word))
                continue
            good = good_key[intent]

            def span(groups):
                r = [pct(c[good], c['matched'] + c['notMatched'] + c['cantSee']) for c in groups.values()]
                return '%d-%d%%' % (min(r), max(r))
            if tries < MIN_TRIES or len(per_signer) < MIN_SIGNERS:
                verdict = 'insufficient data'
            elif total[good] < GATE * tries:
                verdict = 'below gate'
            else:
                verdict, meets = 'meets gate', meets + 1
            lines.append('%s %s %s %d%% (%d/%d) signers %d range %s devices %s cantSee %d %s'
                         % (sign, intent, word, pct(total[good], tries), total[good], tries, len(per_signer),
                            span(per_signer), span(per_device), total['cantSee'], verdict))
        if meets == len(INTENTS):
            eligible.append(sign)
    for (sign, performed), c in sorted(confusion.items()):
        lines.append('confusion: asked %s, signed %s: %d tries, %d matched, %d notMatched, %d cantSee'
                     % (sign, performed, c['matched'] + c['notMatched'] + c['cantSee'], c['matched'], c['notMatched'], c['cantSee']))
    seen = sum((c for c in cells.values()), Counter())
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
    """The frames of a row's recording, or None (outside the manifest's folder, unreadable, or not frames of 21 points)."""
    try:
        path = (folder / row['recordingRef']).resolve()
        if not path.is_relative_to(folder):
            return None
        frames = read_json(path).get('frames')
        return frames if isinstance(frames, list) and frames and all(map(good_frame, frames)) else None
    except (OSError, ValueError, TypeError, KeyError, AttributeError, RecursionError):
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
    bad = validate(checker) if isinstance(checker, dict) else ['not an object']
    if not isinstance(rows, list) or not rows or bad:
        print('FAIL the manifest is not a list of rows, or the checker is not a checker.json')
        return 1
    frames = [read_frames(manifest.parent, r) if isinstance(r, dict) and isinstance(r.get('recordingRef'), str) else None
              for r in rows]
    faults = integrity(rows, frames)
    if faults:
        print('\n'.join(faults))
        return 1
    print('\n'.join(report(*tally(rows, frames, checker['signs'], load_numbers()))))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
