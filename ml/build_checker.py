"""Build a sign checker from the recordings in ml/data/ and print each sign's rates (S3-17, FR-40, FR-47).

Usage: python -X utf8 ml/build_checker.py [data folder] [file to write]
         (a version 1 checker; from the code folder; the data folder defaults to ml/data)
       python -X utf8 ml/build_checker.py --freeze <frozen candidate> [file to write]   (a version 2 checker, RG-5b; see export)
       python -X utf8 ml/build_checker.py --net <manifest.json> <build folder> <signers folder> <file to write>
         (a version 3 checker, SC-SMARTER-2a; see net_main; numpy, from ml/requirements.txt. shared/models/checker.json is one
         since SC-SMARTER-2d; its size and hash go in shared/models/list.json)
The file to write defaults to shared/models/checker.json, where a checker older than version 3 is refused (write_checker).

A recording is ml/data/[<batch>/]<sign>.<take>[.<claim>].hands.json from the study build's recorder (S3-16):
{version: 1, hands, sign, take, fps, frames}. Only the owner's hands and the two OS-2c sources (os2c-drive, os2c-kaggle;
owner, 2026-12-11) build a checker: internet-temp, volunteer and any other claim are refused (F-263, RG-2 F-443). Each
folder is one batch (a source or a signer code, never a name), so two batches may each hold sign-a take 1; the same
frames in two files are refused wherever they are. A frame's aspect (the picture's width / height) is optional: 1 when
absent, as in judge.ts.
Per sign, with judge.py's maths (judge.ts):
- examples: one vector per take, the median number by number of the take's usable frames' 63 features.
- lookAlikes: the sign's group below plus its NEAREST closest signs of the same kind (by take vectors).
- Leave one out: each own take is measured against the vectors (and paths) of the other own takes.
  hold: passLine = PASS_ROOM * the PASS_SHARE quantile of the frames' own distances; gap = GAP_SHARE * the median
  margin (nearest look-alike distance minus own distance); holdMs = HOLD_SHARE * the median longest good run, at most
  HOLD_CAP_MS. move: passLine = PASS_ROOM * the largest own shape or path distance; gap = GAP_SHARE * the median margin;
  minMove = MOVE_SHARE * the shortest own path length.
- A sign with gap, passLine, holdMs (hold) or minMove (move) not above 0 is left out of the file and the rest are rebuilt
  without it (WARN line; it stays in Learn and Quiz, FR-47). Fewer than MIN_SIGNS signs in the file, or a letter with
  fewer than MIN_TAKES takes, exits 1.
Rates: accept% = own takes matched by the entry built without them; reject% = other signs' takes not matched.
Only numbers leave ml/data/: take medians and 16-point paths, rounded to 6 places. No point list or path is printed.
"""
import hashlib
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
from features import (distance, frame_features, main_hand, median, nearest, net_features, path_distance,  # noqa: E402
                      path_from_frames, path_length, scale, size)
from judge import judge, load_numbers, net_scores  # noqa: E402

CLAIMS = ('owner', 'os2c-drive', 'os2c-kaggle')  # OS-2c (owner, 2026-12-11); internet-temp builds no checker since RG-2
# shortcut: the Alphabet only; widen LETTERS when another card's signs are recorded
LETTERS = ['sign-' + c for c in 'abcdefghijklmnopqrstuvwxyz']
MOVE_SIGNS = ('sign-j', 'sign-z')
LOOK_ALIKE_GROUPS = [
    ['sign-a', 'sign-e', 'sign-s', 'sign-m', 'sign-n', 'sign-t'],  # the fist group
    ['sign-u', 'sign-v', 'sign-r', 'sign-k', 'sign-h', 'sign-g', 'sign-p', 'sign-q'],  # the finger group
    ['sign-j', 'sign-z'],  # told apart by path; a still I or D is refused by minMove, so they are not listed
    ['sign-b', 'sign-f'],
    ['sign-c', 'sign-o'],
]
NEAREST = 3  # L, W, X, Y and every other sign also get their 3 nearest signs as look-alikes
PASS_SHARE, PASS_ROOM, GAP_SHARE, HOLD_SHARE, HOLD_CAP_MS, MOVE_SHARE = 0.9, 1.25, 0.5, 0.5, 1000, 0.5
MIN_TAKES, MIN_SIGNS = 3, 20
MAX_BYTES = 10_000_000  # a 3 s take is about 0.1 MB
FLAGGED = ('sign-e', 'sign-g', 'sign-t')  # the Kaggle E, G and T wait for their FSL form check (RG-3a); --net teaches them for draft builds


def is_num(v):
    return type(v) in (int, float) and math.isfinite(v)


def good_frame(f):
    return (isinstance(f, dict) and is_num(f.get('t')) and is_num(f.get('light')) and isinstance(f.get('hands'), list)
            and ('aspect' not in f or is_num(f['aspect']) and f['aspect'] > 0)
            and all(isinstance(h, dict) and h.get('side') in ('left', 'right') and isinstance(h.get('points'), list)
                    and len(h['points']) == 21 and all(isinstance(p, list) and len(p) == 3 and all(map(is_num, p))
                                                       for p in h['points']) for h in f['hands']))


def read_recording(source):
    """A recording file's dict (or the dict itself); refuses another claim, a missing field or a wrong shape."""
    if not isinstance(source, dict):
        if Path(source).stat().st_size > MAX_BYTES:
            raise ValueError('over %d bytes' % MAX_BYTES)
        source = json.loads(Path(source).read_text('utf-8'))
    d = source
    if not isinstance(d, dict) or d.get('hands') not in CLAIMS:
        raise ValueError('hands must be one of %s' % ', '.join(CLAIMS))
    if type(d.get('version')) is not int or d['version'] != 1 or d.get('sign') not in LETTERS or type(d.get('take')) is not int \
            or not is_num(d.get('fps')) or not isinstance(d.get('frames'), list) or not all(map(good_frame, d['frames'])):
        raise ValueError('not a version 1 recording of sign-a to sign-z with a whole take, fps and frames of 21 points')
    return d


def usable_frames(frames, n):
    """The frames judge.py calls usable (a hand, enough light, inside the margin, near enough: a size and a scale)."""
    m = n['edgeMargin']

    def ok(f):
        h = main_hand(f)
        return (h is not None and f['light'] >= n['tooDarkBelow'] and size(h) >= n['tooFarBelow']
                and scale(h, f.get('aspect', 1)) > 0 and all(m <= p[0] <= 1 - m and m <= p[1] <= 1 - m for p in h['points']))
    return [f for f in frames if ok(f)]


def take_vector(frames, n):
    feats = [v for v in (frame_features(f) for f in usable_frames(frames, n)) if v is not None]
    if not feats:
        raise ValueError('a take with no usable frame')
    return [median([v[i] for v in feats]) for i in range(len(feats[0]))]


def quantile(values, share):
    v = sorted(values)
    return v[min(len(v) - 1, int(share * len(v)))]


def r6(x):
    return round(x, 6)


def longest_run(frames, good):
    best, start = 0, None
    for f in frames:
        if not good(f):
            start = None
            continue
        start = f['t'] if start is None else start
        best = max(best, f['t'] - start)
    return best


def build_entry(sign, own_takes, other_signs, n):
    """The checker entry of one sign from its takes (lists of frames); other_signs maps a sign to its takes."""
    if len(own_takes) < 2:
        raise ValueError('%s: %d takes, 2 needed to build' % (sign, len(own_takes)))
    kind = 'move' if sign in MOVE_SIGNS else 'hold'
    use = [usable_frames(t, n) for t in own_takes]
    if not all(use):
        raise ValueError('%s: a take with no usable frame' % sign)
    vecs = [take_vector(t, n) for t in own_takes]
    other_vecs = {s: [take_vector(t, n) for t in takes] for s, takes in other_signs.items()}
    group = next((g for g in LOOK_ALIKE_GROUPS if sign in g), [])
    same_kind = [s for s in sorted(other_vecs) if (s in MOVE_SIGNS) == (kind == 'move')]
    near = sorted(same_kind, key=lambda s: min(distance(a, b) for a in vecs for b in other_vecs[s]))[:NEAREST]
    look = sorted(({s for s in group if s in other_vecs} | set(near)) - {sign})
    entry = {'kind': kind, 'lookAlikes': look, 'examples': [[r6(x) for x in v] for v in vecs]}
    if kind == 'hold':
        own_d, margins, runs = [], [], []
        for i, frames in enumerate(use):
            refs = vecs[:i] + vecs[i + 1:]
            for feats in filter(None, map(frame_features, frames)):
                d = nearest(feats, refs)
                own_d.append(d)
                margins.append(min((nearest(feats, other_vecs[s]) - d for s in look), default=float('inf')))
        pass_line = PASS_ROOM * quantile(own_d, PASS_SHARE)
        gap = GAP_SHARE * median(margins) if look else pass_line
        for i, take in enumerate(own_takes):
            refs, ok = vecs[:i] + vecs[i + 1:], {id(f) for f in use[i]}

            def good(f):
                if id(f) not in ok:
                    return False
                feats = frame_features(f)
                own = nearest(feats, refs) if feats else float('inf')
                return own <= pass_line and all(nearest(feats, other_vecs[s]) - own >= gap for s in look)
            runs.append(longest_run(take, good))
        entry.update(passLine=r6(pass_line), gap=r6(gap), holdMs=round(min(HOLD_CAP_MS, HOLD_SHARE * median(runs))))
        return entry
    paths = [path_from_frames(u) for u in use]
    if not all(paths):
        raise ValueError('%s: a take with no path' % sign)
    other_paths = {s: [path_from_frames(usable_frames(t, n)) for t in takes] for s, takes in other_signs.items() if s in MOVE_SIGNS}
    dists, margins = [], []
    for i, frames in enumerate(use):
        refs, ref_paths = vecs[:i] + vecs[i + 1:], paths[:i] + paths[i + 1:]
        best_own, best_frame = min((nearest(feats, refs), feats) for feats in filter(None, map(frame_features, frames)))
        own_path = min(path_distance(paths[i], q) for q in ref_paths)
        dists += [best_own, own_path]
        margins.append(min((min(path_distance(paths[i], q) for q in other_paths[s]) - own_path if s in other_paths
                            else nearest(best_frame, other_vecs[s]) - best_own for s in look), default=float('inf')))
    pass_line = PASS_ROOM * max(dists)
    gap = GAP_SHARE * median(margins) if look else pass_line
    entry.update(passLine=r6(pass_line), gap=r6(gap), holdMs=0, minMove=r6(MOVE_SHARE * min(path_length(p) for p in paths)),
                 pathExamples=[[[r6(x), r6(y)] for x, y in p] for p in paths])
    return entry


def faults(entry):
    bad = [k for k in ('gap', 'passLine') if not entry[k] > 0]
    bad += ['holdMs'] if entry['kind'] == 'hold' and not entry['holdMs'] > 0 else []
    bad += ['minMove'] if entry['kind'] == 'move' and not entry['minMove'] > 0 else []
    return bad


def build_all(takes, n):
    """Entries of every sign that passes the gate, rebuilt without the signs left out; and the WARN lines."""
    signs, warns = sorted(takes), []
    while True:
        entries = {s: build_entry(s, takes[s], {o: takes[o] for o in signs if o != s}, n) for s in signs}
        out = [s for s in signs if faults(entries[s])]
        if not out:
            return entries, warns
        for s in out:
            e = entries[s]
            near = min(e['lookAlikes'], key=lambda o: min(distance(a, b) for a in e['examples'] for b in entries[o]['examples']),
                       default='no other sign')
            against = ' against %s' % near if 'gap' in faults(e) else ''  # only the gap depends on another sign
            warns.append('WARN %s: omitted from checker.json (%s <= 0%s); kept in Learn & Quiz only (FR-47)'
                         % (s, ', '.join(faults(e)), against))
        signs = [s for s in signs if s not in out]


def rates(sign, takes, entries, n):
    full = entries[sign]
    accepted = 0
    for i in range(len(takes[sign])):
        rest = takes[sign][:i] + takes[sign][i + 1:]
        e = build_entry(sign, rest, {o: takes[o] for o in entries if o != sign}, n)
        accepted += judge(e, takes[sign][i], n, entries)['kind'] == 'matched'
    others = [t for o in takes if o != sign for t in takes[o]]
    rejected = sum(judge(full, t, n, entries)['kind'] != 'matched' for t in others)
    return 100 * accepted / len(takes[sign]), 100 * rejected / len(others)


def validate(data):
    sys.path.insert(0, str(ROOT / 'tools'))
    from content import check, checker_faults
    shape = json.loads((ROOT / 'shared/content/schemas/checker.schema.json').read_text('utf-8'))
    if data.get('version') == 3:
        return checker_faults(data, shape, {p.stem for p in (ROOT / 'shared/content/signs').glob('*.json')})
    bad = []
    check(data, {'$ref': '#/$defs/versions1and2'}, shape['$defs'], '', bad)
    for s, e in data['signs'].items():
        check(e, {'$ref': '#/$defs/entry'}, shape['$defs'], 'signs.' + s, bad)
        # what the schema's words cannot say (content.check has no allOf): the judge reads 63 numbers a frame, and a move
        # needs its paths and minMove (RG-5: a checker fails closed before a judge reads it)
        if isinstance(e, dict) and isinstance(e.get('examples'), list):
            bad += ['signs.%s.examples[%d] has %d numbers, not 63' % (s, i, len(r))
                    for i, r in enumerate(e['examples']) if isinstance(r, list) and len(r) != 63]
        if isinstance(e, dict) and e.get('kind') == 'move':
            bad += ['signs.%s.%s is missing' % (s, k) for k in ('pathExamples', 'minMove') if k not in e]
        if isinstance(e, dict) and e.get('kind') == 'hold':  # a hold of 0 ms would pass on one good frame
            bad += ['signs.%s.%s is only for kind move' % (s, k) for k in ('pathExamples', 'minMove') if k in e]
            bad += ['signs.%s.holdMs is not above 0' % s] if not (is_num(e.get('holdMs')) and e['holdMs'] > 0) else []
        if isinstance(e, dict):  # version 2 weighs its distances (RG-5b); a version 1 entry must not
            v2 = data.get('version') == 2
            bad += ['signs.%s.%s is %s' % (s, k, 'missing' if v2 else 'only for version 2')
                    for k in ('spread', 'depthWeight') if (k in e) != v2]
            # the schema has no maximum: a weight dw / spread stays finite with dw at most 1 (spread has its minimum)
            bad += ['signs.%s.depthWeight is over 1' % s] if is_num(e.get('depthWeight')) and e['depthWeight'] > 1 else []
    return bad


def load_takes(folder):
    """Every recording under folder as ({sign: [frames]}, {claim}); ValueError on a refused file, a take twice in one batch or the
    same frames twice (a copied file would count one take twice and read as a perfect left-out match)."""
    takes, claims, same = {}, set(), {}
    # a browser saves a second file of one name as "<name>.hands (1).json", which the glob below would skip unseen
    renamed = sum(not p.name.endswith('.hands.json') for p in folder.glob('**/*.hands*.json'))
    if renamed:
        raise ValueError('%d recording file(s) renamed by the browser: give each batch its own folder' % renamed)
    for p in sorted(folder.glob('**/*.hands.json')):
        try:
            d = read_recording(p)
        except (OSError, ValueError, RecursionError) as e:
            # an OSError's text holds the path, so only its kind is printed; no file or batch name or point leaves ml/data/
            raise ValueError('a recording: %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        # the name the recorder gave it (recorder.ts recordingFile), so a renamed or mislabelled file shows; one folder
        # (a batch) then cannot hold one sign, take and claim twice
        take = '%s: take %d (%s)' % (d['sign'], d['take'], d['hands'])
        if p.name != '%s.%d.%shands.json' % (d['sign'], d['take'], '' if d['hands'] == 'owner' else d['hands'] + '.'):
            raise ValueError('%s: the file name says another sign, take or claim' % take)
        # 1 and 1.0 are one number, so a copy saved by another tool is still the same frames
        text = json.dumps(json.loads(json.dumps(d['frames']), parse_int=float), sort_keys=True)
        frames = hashlib.sha256(text.encode('utf-8')).hexdigest()
        if frames in same:
            raise ValueError('%s has the same frames as %s' % (take, same[frames]))
        same[frames] = take
        takes.setdefault(d['sign'], []).append(d['frames'])
        claims.add(d['hands'])
    return takes, claims


def write_checker(path, text):
    """Write a checker's text to path, or to shared/models/checker.json with no path. False, with a FAIL line and nothing
    written, for a checker older than version 3 over that file."""
    live = ROOT / 'shared/models/checker.json'
    path, version = Path(path or live), json.loads(text)['version']
    if version < 3 and path.resolve() == live.resolve():
        print('FAIL a version %d checker is older than version 3, so shared/models/checker.json is left as it was; '
              'name another file to write' % version)
        return False
    path.write_text(text, 'utf-8')
    return True


def export(frozen):
    """A version 2 checker of a candidate frozen by compare_field.py (RG-5b), and its WARN lines. The candidate is raw
    features, a nearest example (1nn) over every fit frame, each number divided by its fit spread and depth times the
    depth weight; a frame's rival is every other letter. So each letter gets its own frames' examples, every other
    letter as a look-alike, and the spread and depth weight, and the judge computes the same margin. ValueError on a
    claim that may not ship (only owner, OS-2a, and the OS-2c sources), on E, G or T, or on a freeze this judge cannot carry."""
    claims = frozen.get('claims')
    if not isinstance(claims, list) or not claims or not set(claims) <= set(CLAIMS):
        raise ValueError('the freeze names the claims %s; only %s may build a checker' % (json.dumps(claims), ', '.join(CLAIMS)))
    if (frozen.get('kind'), frozen.get('matcher')) != ('raw', '1nn'):
        raise ValueError('the judge carries raw features and a 1nn matcher, not %s/%s' % (frozen.get('kind'), frozen.get('matcher')))
    zw = frozen.get('zWeight')
    # shortcut: depth weight 0 or 1 only, where the freeze's examples and spread already are the judge's; another weight
    # needs their depth numbers divided by it first
    if type(zw) not in (int, float) or zw not in (0, 1) or frozen.get('weight') != [1, 1, zw] * 21:
        raise ValueError('a depth weight of 0 or 1, on the depth numbers only')
    classes = frozen.get('classes') or []
    flagged = sorted(set(classes) & set(FLAGGED))
    if flagged:
        raise ValueError('%s wait for their FSL form check' % ', '.join(flagged))
    thresholds = frozen.get('thresholds') or {}
    missing = [s for s in classes if s not in thresholds]
    if missing:  # leaving a letter out would take its frames away from every other letter's rivals
        raise ValueError('%s have no thresholds' % ', '.join(missing))
    moves = frozen.get('moves') or {}
    if not isinstance(moves, dict) or not all(isinstance(m, dict) for m in moves.values()):
        raise ValueError('moves is not an object of objects')
    if any(m.get('paths') for m in moves.values()):
        raise ValueError('move signs with fit paths: this export has no rule for them yet')
    labels, examples = frozen.get('labels'), frozen.get('examples')
    if not (isinstance(labels, list) and isinstance(examples, list) and len(labels) == len(examples)
            and all(type(x) is int and 0 <= x < len(classes) for x in labels)):
        raise ValueError('every example needs one label, the index of a class')
    warns = ['WARN %s: no fit path, left out of checker.json; kept in Learn & Quiz only (FR-47)' % s for s in sorted(moves)]
    signs = {}
    for c, s in enumerate(classes):
        t = thresholds[s]
        signs[s] = {'kind': 'hold', 'passLine': t['cutoff'], 'gap': t['gap'], 'holdMs': t['holdMs'],
                    'lookAlikes': [o for o in classes if o != s],
                    'examples': [e for e, label in zip(examples, labels) if label == c],
                    'spread': frozen['std'], 'depthWeight': zw}
    return {'version': 2, 'signs': signs}, warns


def export_main(path, out=None):
    try:
        if path.stat().st_size > 2 * MAX_BYTES:
            raise ValueError('over %d bytes' % (2 * MAX_BYTES))
        frozen = json.loads(path.read_text('utf-8'), parse_constant=lambda c: float('nan'))  # a NaN fails validate
        data, warns = export(frozen)
    except (OSError, ValueError, KeyError, TypeError) as e:
        print('FAIL the freeze: %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        return 1
    bad = validate(data)
    if bad:
        print('\n'.join('FAIL checker.json: %s' % b for b in bad[:20]))
        return 1
    for w in warns:
        print(w)
    # one line and no line end: a Windows checkout (core.autocrlf) has nothing to turn into CRLF, so the size and hash in
    # shared/models/list.json (tools/size.py) hold on every machine
    text = json.dumps(data, sort_keys=True, separators=(',', ':'))
    if not write_checker(out, text):
        return 1
    print('version 2, %d signs, %d examples, %d bytes, from claims %s' % (
        len(data['signs']), sum(len(e['examples']) for e in data['signs'].values()), len(text.encode('utf-8')),
        ', '.join(frozen['claims'])))
    return 0


def net_text(m, line, letters, moves=None):
    """A net of compare_smarter.py and its pass line as the text of a version 3 checker: 6 significant digits, one line and
    no line end, as export_main. moves makes the part of the signs that move from the file's mean and spread (moves.py)."""
    import compare_smarter as cs

    def nums(v):
        return [float('%.6g' % x) for x in v]
    into, out, into_bias, out_bias = m['W']
    data = {'version': 3, 'letters': letters, 'mean': nums(m['mean']), 'spread': nums(m['std']),
            'hidden': {'weights': [nums(r) for r in into.T], 'bias': nums(into_bias)},
            'output': {'weights': [nums(r) for r in out.T], 'bias': nums(out_bias)}, 'passLine': line,
            'hold': {'holdMs': cs.HOLD_MS, 'forgiveMs': cs.FORGIVE_MS, 'minGood': cs.MIN_GOOD, 'goodShare': cs.GOOD_SHARE}}
    if moves:
        data['moves'] = moves(data['mean'], data['spread'])
    return json.dumps(data, sort_keys=True, separators=(',', ':'))


def net_drift(data, m, P):
    """(largest score difference, hands with another answer) of the judge reading data and the net m, over the hands P."""
    import compare_smarter as cs
    line, off, other = data['passLine'], 0, 0
    for p, want in zip(P.tolist(), cs.score(m, P).tolist()):
        got = net_scores(data, net_features({'hands': [{'side': 'right', 'points': p}]}))
        off = max(off, *(abs(a - b) for a, b in zip(got, want)))
        other += [s >= line and s == max(got) for s in got] != [s >= line and s == max(want) for s in want]
    return off, other


def net_main(manifest, build, signers, path):
    """Write the version 3 checker of the pick of SC-SMARTER-1, net/both/variants, taught on every hand of both OS-2c sources
    and, with ml/moves.py, J and Z from their one Drive take each and the cleared signers of the signers folder. E, G, T, J and
    Z still wait for their FSL check: the owner let them into the dev and study builds (2026-12-27), and draft signs never reach a normal build. The seeds are
    compare_smarter's own, so the same hands give the same bytes. Nothing is written unless the judge, reading the text back,
    gives the net's own scores."""
    import compare_letters as cl  # here, as they need numpy and import this file
    import compare_smarter as cs
    import moves as mv
    try:
        n = load_numbers()
        hands, people = (cs.load(manifest, build, n), cl.load_new(manifest, n)), mv.load_people(mv.load_moves(manifest), signers, n)
    except (OSError, ValueError, RecursionError, KeyError, TypeError) as e:
        print('FAIL %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        return 1
    P, y, calib = cl.everything(*hands)
    m, line = cl.net(P, y, calib, cl.PAIRS24)
    text = net_text(m, line, cl.A24, lambda mean, spread: mv.moves_part(people, P, y, mean, spread))
    data = json.loads(text)
    bad = validate(data)
    if not bad:
        off, other = net_drift(data, m, P)
        if off > 1e-4 or other:
            bad = ['the file does not give the scores of its net: up to %.6f away, %d hands with another answer' % (off, other)]
    if bad:
        print('\n'.join('FAIL the checker: %s' % b for b in bad[:20]))
        return 1
    if not write_checker(path, text):
        return 1
    print('version 3, %d letters and %d that move, line %.2f, %d numbers, %d bytes, sha256 %s; %d hands read back, scores within %.1e of the net'
          % (len(cl.A24), len(data['moves']['signs']), line, cs.numbers_in(m), len(text.encode('utf-8')), hashlib.sha256(text.encode('utf-8')).hexdigest(), len(P), off))
    return 0


def main():
    if len(sys.argv) in (3, 4) and sys.argv[1] == '--freeze':
        return export_main(Path(sys.argv[2]), *sys.argv[3:])
    if len(sys.argv) == 6 and sys.argv[1] == '--net':
        return net_main(*sys.argv[2:])
    folder = Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / 'data'
    n = load_numbers()
    try:
        takes, claims = load_takes(folder)
    except ValueError as e:
        print('FAIL %s' % e)
        return 1
    short = ['FAIL %s: %d takes, %d needed' % (s, len(takes.get(s, [])), MIN_TAKES)
             for s in sorted(set(LETTERS) | set(takes)) if len(takes.get(s, [])) < MIN_TAKES]
    if short:
        print('\n'.join(short))
        return 1
    try:
        entries, warns = build_all(takes, n)
    except ValueError as e:
        print('FAIL %s' % e)
        return 1
    data = {'version': 1, 'signs': entries}
    bad = validate(data)
    if bad:
        print('\n'.join('FAIL checker.json: %s' % b for b in bad))
        return 1
    print('sign kind accept% reject% gap takes')
    for s in sorted(entries):
        a, r = rates(s, takes, entries, n)
        print('%s %s %.0f %.0f %.4f %d' % (s, entries[s]['kind'], a, r, entries[s]['gap'], len(takes[s])))
    for w in warns:
        print(w)
    print("rates are on the recorded takes (hands: %s), with one take left out; the Recognition Accuracy Test of other "
          "signers (NFR-10, NFR-11) is the real measure" % ', '.join(sorted(claims)))
    if len(entries) < MIN_SIGNS:
        print('FAIL %d signs pass, %d needed' % (len(entries), MIN_SIGNS))
        return 1
    out = sys.argv[2] if len(sys.argv) > 2 else None
    return 0 if write_checker(out, json.dumps(data, sort_keys=True, indent=2) + '\n') else 1


if __name__ == '__main__':
    sys.exit(main())
