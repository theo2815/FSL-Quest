"""The judge: a line-by-line copy of web/src/lib/signcheck/judge.ts (its header comment has the maths). It passes the
examples of shared/rules/signcheck/ unchanged (ml/test_examples.py).

Version 3 (SC-SMARTER-2a), its cases in shared/rules/signcheck/v3/: entries_of gives each letter an entry that carries the
net, and judge, frame_test and answer_from_marks read it. Usable frames, reasons and hints are as before; net_scores,
forgiving_step and, for the signs that move (SC-ALPHABET-1), move_test are what is new."""
import json
import math
from pathlib import Path

from features import (frame_features, main_hand, nearest, net_features, path_distance, path_from_frames, path_length, scale,
                      size, weights)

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
    if frames and mean([f['light'] for f in frames]) < n['tooDarkBelow']:
        return 'too-dark'
    if not with_hand:
        return 'no-hand'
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


def entries_of(checker):
    """{sign: entry} of a checker file. A version 3 file has one net for all its letters, so each entry points to it and to
    the letter's place in its scores; every other letter is a look-alike, as each is a rival in the scores."""
    if checker['version'] != 3:
        return checker['signs']
    letters = checker['letters']
    moving = checker.get('moves', {}).get('signs', [])
    return {**{s: {'kind': 'hold', 'net': checker, 'at': i, 'lookAlikes': [o for o in letters if o != s]} for i, s in enumerate(letters)},
            **{m['sign']: {'kind': 'hold', 'holdMs': 0, 'net': checker, 'move': m, 'lookAlikes': []} for m in moving}}


def net_scores(net, feats):
    """Each letter's score, 0 to 1. x = (feature - mean) / spread; hidden unit j = max(0, x . hidden.weights[j] +
    hidden.bias[j]); letter k = 1 / (1 + exp(-z)), z = units . output.weights[k] + output.bias[k] held to -30 to 30."""
    def layer(v, to):
        return [sum(a * b for a, b in zip(v, row)) + bias for row, bias in zip(to['weights'], to['bias'])]
    x = [(f - m) / s for f, m, s in zip(feats, net['mean'], net['spread'])]
    units = [max(0.0, u) for u in layer(x, net['hidden'])]
    return [1 / (1 + math.exp(-min(30.0, max(-30.0, z)))) for z in layer(units, net['output'])]


# A window of a move: its fewest frames, and the least share of its time they must span
MOVE_FRAMES, MOVE_SPAN = 5, 0.8


def about_middle(path):
    """(the path about its mean point with the longer side of its box as 1, that side); None for the path when it has no size."""
    size = max(max(p[k] for p in path) - min(p[k] for p in path) for k in (0, 1))
    mid = [mean([p[k] for p in path]) for k in (0, 1)]
    return [[(p[0] - mid[0]) / size, (p[1] - mid[1]) / size] for p in path] if size > 0 else None, size


def move_test(net, move):
    """Whether the sign's move ends at this usable frame. Called once per try, with every usable frame in turn: it keeps the
    frames of the longest window. The rule of a window is in checker.schema.json, moves."""
    rule, kept = net['moves'], []

    def test(f, feats):
        z = move['hand']['bias'] + sum(w * (v - m) / s for w, v, m, s in zip(move['hand']['weights'], feats[40:75], net['mean'][40:75], net['spread'][40:75]))
        kept.append((f, 1 / (1 + math.exp(-min(30.0, max(-30.0, z))))))
        kept[:] = [k for k in kept if f['t'] - k[0]['t'] <= max(rule['spansMs'])]
        return any(ends(f['t'], ms) for ms in rule['spansMs'])

    def ends(t, ms):
        part = [k for k in kept if t - k[0]['t'] <= ms]
        times = [k[0]['t'] for k in part]
        if len(part) < MOVE_FRAMES or t - times[0] < MOVE_SPAN * ms or any(b - a > rule['gapMs'] for a, b in zip(times, times[1:])):
            return False
        if not mean([k[1] for k in part]) >= rule['handLine']:  # a hand score that is no number never passes
            return False
        path, size = about_middle(path_from_frames([k[0] for k in part], move['point']))
        if path is None or not size >= rule['minMove']:
            return False
        own = path_distance(path, move['path'])
        return own <= move['passLine'] and all(own <= path_distance(path, o['path']) for o in rule['signs'])
    return test


HOLD_START = {'start': None, 'anyGood': False, 'passedAt': None}


def frame_test(entry, n, others=None):
    """Called once per try; the look-alikes and weights are built on the try's first usable frame (as judge.ts)."""
    others = others or {}
    built = []
    moved = move_test(entry['net'], entry['move']) if 'move' in entry else None

    def test(f):
        usable = is_usable(f, n)
        if not usable:
            return {'t': f['t'], 'light': f['light'], 'usable': False, 'good': False}
        feats = net_features(f) if 'net' in entry else None
        if feats and not all(map(math.isfinite, feats)):  # a depth that is no number: this frame cannot be read
            return {'t': f['t'], 'light': f['light'], 'usable': False, 'good': False}
        if moved:  # good: the move ends here
            return {'t': f['t'], 'light': f['light'], 'usable': True, 'good': moved(f, feats)}
        if 'net' in entry:  # good: the letter's score is the highest (a tie counts) and at least the pass line
            scores = net_scores(entry['net'], feats)  # never None: a usable hand has a scale
            own = scores[entry['at']]
            return {'t': f['t'], 'light': f['light'], 'usable': True, 'good': own >= entry['net']['passLine'] and all(own >= s for s in scores)}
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


FORGIVING_START = {'start': None, 'last': None, 'good': 0, 'all': 0, 'anyGood': False, 'passedAt': None}


def forgiving_step(run, m, hold):
    """hold_step of a version 3 checker. A run starts at a good frame and lives while no two good frames next to each other
    are more than forgiveMs apart; a bad frame inside it counts in all. It passes at a good frame at least holdMs after its
    start, with at least minGood good frames that are at least goodShare of all its frames. A pass is kept."""
    if run['passedAt'] is not None:
        return run
    t, start = m['t'], run['start']
    if start is not None and t - run['last'] > hold['forgiveMs']:
        start = None
    if not m['good']:
        return dict(run, start=start, all=run['all'] + 1)
    good, every = (1, 1) if start is None else (run['good'] + 1, run['all'] + 1)
    start = t if start is None else start
    passed = t - start >= hold['holdMs'] and good >= hold['minGood'] and good >= hold['goodShare'] * every
    return {'start': start, 'last': t, 'good': good, 'all': every, 'anyGood': True, 'passedAt': t if passed else None}


def hold_run(entry, marks):
    """The run after all marks, by the entry's own rule."""
    net = None if 'move' in entry else entry.get('net')  # a move passes at its first good frame
    run = FORGIVING_START if net else HOLD_START
    for m in marks:
        run = forgiving_step(run, m, net['hold']) if net else hold_step(run, m, entry['holdMs'])
    return run


def answer_from_marks(entry, frames, marks, n):
    usable = [m for m in marks if m['usable']]
    if not usable:
        return {'kind': 'cant-see', 'reason': cant_see_reason(frames, n)}
    run = hold_run(entry, marks)
    if run['passedAt'] is not None:
        return {'kind': 'matched'}
    dim = mean([m['light'] for m in usable]) < HINT_MARGIN * n['tooDarkBelow']
    if 'move' in entry:
        return {'kind': 'not-matched', 'hint': 'light' if dim else 'slower'}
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
