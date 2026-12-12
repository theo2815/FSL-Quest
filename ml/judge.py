"""The judge: a line-by-line copy of web/src/lib/signcheck/judge.ts (its header comment has the maths). It passes the
examples of shared/rules/signcheck/ unchanged (ml/test_examples.py)."""
import json
from pathlib import Path

from features import frame_features, main_hand, nearest, path_distance, path_from_frames, path_length, scale, size, weights

# shortcut: a first guess, S3-31 retunes it with the other signCheck values (as judge.ts)
HINT_MARGIN = 2
INF = float('inf')
ROOT = Path(__file__).resolve().parent.parent


def load_numbers():
    return json.loads((ROOT / 'shared/rules/numbers.json').read_text('utf-8'))['signCheck']


def mean(v):
    return sum(v) / len(v)


def inside(h, n):
    m = n['edgeMargin']
    return all(m <= p[0] <= 1 - m and m <= p[1] <= 1 - m for p in h['points'])


def near(f, h, n):
    return size(h) >= n['tooFarBelow'] and scale(h, f.get('aspect', 1)) > 0


def is_usable(f, n):
    h = main_hand(f)
    return h is not None and f['light'] >= n['tooDarkBelow'] and inside(h, n) and near(f, h, n)


def cant_see_reason(frames, n):
    with_hand = [(f, h) for f, h in ((f, main_hand(f)) for f in frames) if h is not None]
    if not with_hand:
        return 'no-hand'
    if mean([f['light'] for f in frames]) < n['tooDarkBelow']:
        return 'too-dark'
    out = len([h for _, h in with_hand if not inside(h, n)])
    far = len([h for f, h in with_hand if not near(f, h, n)])
    return 'partly-out' if out >= far else 'too-far'


def look_alikes(entry, others):
    alike = []
    for sign in entry['lookAlikes']:
        if sign not in others:
            raise ValueError('no entry for look-alike %s' % sign)
        alike.append(others[sign])
    return alike


HOLD_START = {'start': None, 'anyGood': False, 'passedAt': None}


def frame_test(entry, n, others=None):
    """Called once per try; the look-alikes and weights are built on the try's first usable frame (as judge.ts)."""
    others = others or {}
    built = []

    def test(f):
        usable = is_usable(f, n)
        if not usable:
            return {'t': f['t'], 'light': f['light'], 'usable': False, 'good': False}
        if not built:
            built.append((look_alikes(entry, others), weights(entry)))  # the asked entry's weights, for its look-alikes too
        alike, w = built[0]
        feats = frame_features(f)
        own = nearest(feats, entry['examples'], w) if feats is not None else INF
        good = feats is not None and own <= entry['passLine'] and all(
            nearest(feats, o['examples'], w) - own >= entry['gap'] for o in alike)
        return {'t': f['t'], 'light': f['light'], 'usable': True, 'good': good}
    return test


def hold_step(run, m, hold_ms):
    if run['passedAt'] is not None:
        return run
    if not m['good']:
        return dict(run, start=None)
    start = m['t'] if run['start'] is None else run['start']
    return {'start': start, 'anyGood': True, 'passedAt': m['t'] if m['t'] - start >= hold_ms else None}


def answer_from_marks(entry, frames, marks, n):
    usable = [m for m in marks if m['usable']]
    if not usable:
        return {'kind': 'cant-see', 'reason': cant_see_reason(frames, n)}
    run = HOLD_START
    for m in marks:
        run = hold_step(run, m, entry['holdMs'])
        if run['passedAt'] is not None:
            return {'kind': 'matched'}
    dim = mean([m['light'] for m in usable]) < HINT_MARGIN * n['tooDarkBelow']
    return {'kind': 'not-matched', 'hint': 'slower' if run['anyGood'] else 'light' if dim else 'distance'}


def judge(entry, frames, n, others=None):
    if entry['kind'] == 'hold':
        test = frame_test(entry, n, others)
        return answer_from_marks(entry, frames, [test(f) for f in frames], n)
    usable = [f for f in frames if is_usable(f, n)]
    if len(usable) < 2:
        return {'kind': 'cant-see', 'reason': cant_see_reason(frames, n)}
    alike = look_alikes(entry, others or {})
    dim = mean([f['light'] for f in usable]) < HINT_MARGIN * n['tooDarkBelow']
    return judge_move(entry, usable, alike, dim, weights(entry))  # the asked entry's weights, for its look-alikes too


def judge_move(entry, usable, alike, dim, w):
    min_move = entry.get('minMove', 0)
    best_own_shape = INF
    best_frame = []
    for f in usable:
        feats = frame_features(f)
        if feats is None:
            continue
        own = nearest(feats, entry['examples'], w)
        if own < best_own_shape:
            best_own_shape, best_frame = own, feats
    path = path_from_frames(usable)
    length = path_length(path)

    def path_to(refs):
        return min((path_distance(path, r) for r in refs), default=INF)

    own_path = path_to(entry.get('pathExamples') or []) if path else INF
    clear = all(path_to(o['pathExamples']) - own_path >= entry['gap'] if o['kind'] == 'move' and o.get('pathExamples')
                else nearest(best_frame, o['examples'], w) - best_own_shape >= entry['gap'] for o in alike)
    if best_own_shape <= entry['passLine'] and length >= min_move and own_path <= entry['passLine'] and clear:
        return {'kind': 'matched'}
    return {'kind': 'not-matched', 'hint': 'light' if dim else 'slower' if length < min_move else 'distance'}
