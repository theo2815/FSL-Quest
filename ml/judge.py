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


def judge(entry, frames, n, others=None):
    others = others or {}

    def inside(h):
        m = n['edgeMargin']
        return all(m <= p[0] <= 1 - m and m <= p[1] <= 1 - m for p in h['points'])

    def near(f, h):
        return size(h) >= n['tooFarBelow'] and scale(h, f.get('aspect', 1)) > 0

    def is_usable(f):
        h = main_hand(f)
        return h is not None and f['light'] >= n['tooDarkBelow'] and inside(h) and near(f, h)

    usable = [f for f in frames if is_usable(f)]
    if len(usable) < (2 if entry['kind'] == 'move' else 1):
        with_hand = [(f, h) for f, h in ((f, main_hand(f)) for f in frames) if h is not None]
        if not with_hand:
            return {'kind': 'cant-see', 'reason': 'no-hand'}
        if mean([f['light'] for f in frames]) < n['tooDarkBelow']:
            return {'kind': 'cant-see', 'reason': 'too-dark'}
        out = len([h for _, h in with_hand if not inside(h)])
        far = len([h for f, h in with_hand if not near(f, h)])
        return {'kind': 'cant-see', 'reason': 'partly-out' if out >= far else 'too-far'}
    alike = []
    for sign in entry['lookAlikes']:
        if sign not in others:
            raise ValueError('no entry for look-alike %s' % sign)
        alike.append(others[sign])
    dim = mean([f['light'] for f in usable]) < HINT_MARGIN * n['tooDarkBelow']
    w = weights(entry)  # the asked entry's, for its look-alikes' examples too
    if entry['kind'] == 'hold':
        return judge_hold(entry, frames, alike, is_usable, dim, w)
    return judge_move(entry, usable, alike, dim, w)


def judge_hold(entry, frames, alike, is_usable, dim, w):
    def good(f):
        if not is_usable(f):
            return False
        feats = frame_features(f)
        if feats is None:
            return False
        own = nearest(feats, entry['examples'], w)
        return own <= entry['passLine'] and all(nearest(feats, o['examples'], w) - own >= entry['gap'] for o in alike)

    any_good = False
    start = None
    for f in frames:
        if not good(f):
            start = None
            continue
        any_good = True
        if start is None:
            start = f['t']
        if f['t'] - start >= entry['holdMs']:
            return {'kind': 'matched'}
    return {'kind': 'not-matched', 'hint': 'slower' if any_good else 'light' if dim else 'distance'}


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
