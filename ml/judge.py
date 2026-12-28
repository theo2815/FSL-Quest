"""The judge: a line-by-line copy of web/src/lib/signcheck/judge.ts (its header comment has the maths). It passes the
examples of shared/rules/signcheck/ unchanged (ml/test_examples.py).

Version 3 (SC-SMARTER-2a), its cases in shared/rules/signcheck/v3/: entries_of gives each letter an entry that carries the
net, and judge, frame_test and answer_from_marks read it. Usable frames, reasons and hints are as before; net_scores,
forgiving_step and, for the signs that move (SC-MOVE-1), move_test are what is new."""
import json
import math
from functools import reduce
from operator import add
from pathlib import Path

from features import (frame_features, main_hand, median, nearest, net_features, path_distance, path_from_frames, path_length, scale,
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


def strokes_made(kept, rule, move):
    """How many of the sign's three strokes these frames end with; 3 is the whole move. The maths is in judge.ts."""
    m = median([k['scale'] for k in kept])
    flip = -1 if 2 * sum(k['left'] for k in kept) > len(kept) else 1  # one side for the whole move: a side that flips would make the path jump
    tip = [[flip * k['tip'][0] / m, k['tip'][1] / m] for k in kept]
    best, last, way = [None, None, None], 0, 0
    for b in range(1, len(tip)):
        step = [tip[b][0] - tip[last][0], tip[b][1] - tip[last][1]]
        long = math.hypot(*step)
        if not long >= rule['step']:
            continue
        if kept[b]['t'] - kept[last]['t'] > rule['restMs']:  # after a rest the move starts again
            best, way = [None, None, None], 0
        new = []
        for j, stroke in enumerate(move['strokes']):
            come = best[j - 1] if j else {'score': 0, 'along': [0, 0, 0], 'length': 0, 'before': way, 'starts': []}
            come = come and dict(come, starts=come['starts'] + [last])
            old = best[j] if best[j] and not (come and come['score'] > best[j]['score']) else come
            along = step[0] * stroke[0] + step[1] * stroke[1]
            new.append(old and {'score': old['score'] + along - rule['cost'] * long, 'length': old['length'] + long, 'before': old['before'], 'starts': old['starts'],
                                'along': [v + along if i == j else v for i, v in enumerate(old['along'])]})
        best, last, way = new, b, way + long

    def made(j):
        run = best[j]
        if not run:
            return False
        total, start = sum(run['along']), run['starts'][0]
        as_made = [[tip[t][i] - tip[f][i] for i in (0, 1)] for f, t in zip(run['starts'], run['starts'][1:] + [last])]
        if not (rule['minMove'] * (j + 1) / 3 <= total <= rule['maxMove'] and total >= move['passLine'] * run['length']
                and run['before'] <= rule['maxBefore'] * max(total, rule['minMove'])
                and all(run['along'][i] >= max(move['minShare'][i] * total, move['minCos'] * math.hypot(*v)) for i, v in enumerate(as_made))
                and mean([k['hand'] for k in kept[start:]]) >= rule['handLine']):
            return False
        if j < 2:
            return True
        for i in (0, 1):  # a bend counts to the side the sign bends to
            bend = turn(as_made[i], as_made[i + 1]) / (math.hypot(*as_made[i]) * math.hypot(*as_made[i + 1]))
            if not (bend if turn(move['strokes'][i], move['strokes'][i + 1]) > 0 else -bend) >= move['minBend'][i]:
                return False
        return flip * (kept[last]['palm'] - kept[start]['palm']) / (m * m) >= move['minPalm']
    return next((j + 1 for j in (2, 1, 0) if made(j)), 0)


def turn(a, b):
    return a[0] * b[1] - a[1] * b[0]


def move_test(net, move):
    """How many strokes of the sign's move are made at this usable frame, 3 when it is whole. Called once per try, with every
    usable frame in turn: it keeps the last maxMs of them, and starts again after a gap over gapMs."""
    rule, kept = net['moves'], []

    def test(f, feats):
        z = move['hand']['bias'] + sum(w * (v - m) / s for w, v, m, s in zip(move['hand']['weights'], feats[40:75], net['mean'][40:75], net['spread'][40:75]))
        h, a = main_hand(f), f.get('aspect', 1)
        (x, y), wrist, index, pinky = (h['points'][i][:2] for i in (move['point'], 0, 5, 17))
        palm = a * turn([index[i] - wrist[i] for i in (0, 1)], [pinky[i] - wrist[i] for i in (0, 1)])
        if kept and f['t'] - kept[-1]['t'] > rule['gapMs']:
            kept.clear()
        kept.append({'t': f['t'], 'tip': [a * x, y], 'palm': palm, 'scale': scale(h, a), 'left': h['side'] == 'left',
                     'hand': 1 / (1 + math.exp(-min(30.0, max(-30.0, z))))})
        kept[:] = [k for k in kept if f['t'] - k['t'] <= rule['maxMs']]
        return strokes_made(kept, rule, move)
    return test


HOLD_START = {'start': None, 'anyGood': False, 'passedAt': None}


def frame_test(entry, n, others=None):
    """Called once per try; the look-alikes and weights are built on the try's first usable frame (as judge.ts)."""
    others = others or {}
    built, kept = [], []
    moved = move_test(entry['net'], entry['move']) if 'move' in entry else None

    def test(f):
        usable = is_usable(f, n)
        if not usable:
            return {'t': f['t'], 'light': f['light'], 'usable': False, 'good': False}
        feats = net_features(f) if 'net' in entry else None
        if feats and not all(map(math.isfinite, feats)):  # a depth that is no number: this frame cannot be read
            return {'t': f['t'], 'light': f['light'], 'usable': False, 'good': False}
        if moved:  # good: the whole move is made
            made = moved(f, feats)
            return {'t': f['t'], 'light': f['light'], 'usable': True, 'good': made == 3, 'made': made}
        if 'net' in entry:  # good: the letter's score is the highest (a tie counts) and at least the pass line
            scores = net_scores(entry['net'], feats)  # never None: a usable hand has a scale
            own = scores[entry['at']]
            kept[:] = [k for k in kept if f['t'] - k[0] <= entry['net']['hold']['leadMs']] + [(f['t'], scores)]
            sums = [reduce(add, v) for v in zip(*(k[1] for k in kept))]  # sum() rounds in another way than the other two judges
            return {'t': f['t'], 'light': f['light'], 'usable': True, 'good': own >= entry['net']['passLine'] and all(own >= s for s in scores),
                    'leads': all(sums[entry['at']] >= s for s in sums)}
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
    start, with at least minGood good frames that are at least goodShare of all its frames, and only while the letter leads:
    over the usable frames of the last leadMs no other letter's mean score is higher (SC-STILL-1). A pass is kept."""
    if run['passedAt'] is not None:
        return run
    t, start = m['t'], run['start']
    if start is not None and t - run['last'] > hold['forgiveMs']:
        start = None
    if not m['good']:
        return dict(run, start=start, all=run['all'] + 1)
    good, every = (1, 1) if start is None else (run['good'] + 1, run['all'] + 1)
    start = t if start is None else start
    passed = t - start >= hold['holdMs'] and good >= hold['minGood'] and good >= hold['goodShare'] * every and m.get('leads', True)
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
        return {'kind': 'not-matched', 'hint': 'light' if dim else 'slower' if any(m.get('made') for m in marks) else 'move'}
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
