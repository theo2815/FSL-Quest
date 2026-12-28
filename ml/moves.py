"""The signs that move, J and Z: what a version 3 checker holds of them (SC-ALPHABET-1, SC-MOVE-1, SC-MOVE-2; FR-41, FR-47). Local, offline development.

Usage: python -X utf8 ml/moves.py <manifest.json> <build folder> <signers folder>   (numpy, from ml/requirements.txt)

The people who teach: the one Drive take of each sign, which shows its move twice, and the signers of the signers folder, whose
cleared.json must say so. moves_part makes the checker's moves from them. A sign's strokes are the mean directions of its three
strokes, every person counting the same. Its hand test is a logistic score on the 35 shape numbers that do not change with the
view, taught on the hands of the moves and of the still letter of the same hand (I for J, D for Z) against the other still
letters, all with their variants. The lines below were set on these people (vault, the SC-MOVE-2 journal of 2026-12-28).
Run as a script it writes nothing: it leaves one person out, learns the rest and tries that person. Their points were found in
every frame of a video, so this is kinder than a slow camera. build_checker.py --net writes the checker, taught on everybody:
nobody unseen is left to score that file with. Only counts are printed.
"""
import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare_field as cf  # noqa: E402
import compare_letters as cl  # noqa: E402
import compare_smarter as cs  # noqa: E402
from build_checker import MOVE_SIGNS, net_text, read_recording, usable_frames  # noqa: E402
from evaluate_field import read_json  # noqa: E402
from features import main_hand, median, scale  # noqa: E402
from judge import entries_of, judge, load_numbers  # noqa: E402

RULE = {'maxMs': 4000, 'gapMs': 500, 'restMs': 500, 'step': .2, 'cost': .7, 'minMove': 3.5, 'maxMove': 10.5, 'maxBefore': .75, 'handLine': .3}
# Of each sign: the point whose path is read, the still letter of the same hand, the seconds of the Drive take that show the
# move, its lines, where its strokes roughly go (only to find where one ends), and the letters its hand is most taken for, with
# how much more they count.
SIGNS = {'sign-j': {'point': 20, 'own': 'sign-i', 'parts': ((1.15, 2.35), (3.65, 5.05)),
                    'lines': {'passLine': .65, 'minShare': [.3, .06, .06], 'minCos': .6, 'minBend': [.6, 0], 'minPalm': .5},
                    'rough': ((0, 1), (.9, .42), (.1, -1)), 'alike': {'sign-y': 3}},
         'sign-z': {'point': 8, 'own': 'sign-d', 'parts': ((.55, 2.2), (4.35, 6.12)),
                    'lines': {'passLine': .87, 'minShare': [.15, .2, .08], 'minCos': .75, 'minBend': [.2, .3], 'minPalm': -.5},
                    'rough': ((-1, 0), (.8, .6), (-1, 0)), 'alike': {'sign-q': 8, 'sign-x': 4}}}
SHAPE = slice(40, 75)  # their place among the 81 numbers
COPIES = 3


def load_moves(manifest):
    """{sign: frames} of the one Drive take of each."""
    folder = Path(manifest).resolve().parent
    rows = [r for r in read_json(Path(manifest)) if r.get('performedSign') in SIGNS and r.get('intent') == 'correct' and r['split'] == 'calibration']
    paths = [(folder / r['recordingRef']).resolve() for r in rows]
    if sorted(r['performedSign'] for r in rows) != sorted(MOVE_SIGNS) or not all(p.is_relative_to(folder) for p in paths):
        raise ValueError('not one take of each sign that moves, or a recording outside the manifest folder')
    return {r['performedSign']: read_recording(p)['frames'] for r, p in zip(rows, paths)}


def between(frames, start, end):
    return [f for f in frames if start <= f['t'] <= end]


def load_people(takes, folder, n):
    """{person: {'moves': {sign: [the usable frames of one move]}, 'letters': [(letter, usable frames)], 'all': [(sign, frames)]}}; a signer
    also has 'spans', the letters' whole spans, which start 'all'."""
    people = {'drive': {'moves': {s: [usable_frames(between(takes[s], takes[s][0]['t'] + a * 1000, takes[s][0]['t'] + b * 1000), n) for a, b in SIGNS[s]['parts']]
                                  for s in SIGNS}, 'letters': [], 'all': []}}  # its still letters are among the hands the net learnt
    cleared = read_json(Path(folder) / 'cleared.json')
    if cleared.get('cleared') is not True:
        raise ValueError('the signers are not cleared for training')
    for who, about in cleared['signers'].items():
        frames, spans = read_json(Path(folder) / 'raw' / (who + '.json')), read_json(Path(folder) / (who + '.spans.json'))
        moves = {s: [usable_frames(between(frames, m['startMs'], m['endMs']), n) for m in spans['moves'] if m['sign'] == s] for s in SIGNS}
        still = [(s['sign'], s['startMs'] + about['edgeMs'], s['endMs'] - about['edgeMs']) for s in spans['spans'] if s['sign'] not in SIGNS]
        whole = [(s['sign'], between(frames, s['startMs'], s['endMs'])) for s in spans['spans']]
        people[who] = {'moves': moves, 'letters': [(s, usable_frames(between(frames, a, b), n)[::2]) for s, a, b in still], 'spans': whole,
                       'all': whole + [(m['sign'], between(frames, m['startMs'] - 600, m['endMs'] + 250)) for m in spans['moves']]}
    for who, p in people.items():
        if not all(m and all(len(f) > 4 for f in m) for m in p['moves'].values()):
            raise ValueError('%s: a move without a hand' % who)
    return people


def track(frames, point):
    """The path of the point in palm lengths, x turned round when most of its frames are a left hand, as the judges do."""
    hands = [(main_hand(f), f.get('aspect', 1)) for f in frames]
    m, flip = median([scale(h, a) for h, a in hands]), -1 if 2 * sum(h['side'] == 'left' for h, _ in hands) > len(hands) else 1
    return np.array([[flip * a * h['points'][point][0] / m, h['points'][point][1] / m] for h, a in hands])


def strokes_of(path, rough):
    """The directions of the three strokes of a move, cut where they follow the rough ones best."""
    u = np.array(rough, float)
    along = np.vstack([np.zeros(3), np.cumsum(np.diff(path, axis=0) @ (u / np.hypot(*u.T)[:, None]).T, 0)])
    _, a, b = max((along[a, 0] + along[b, 1] - along[a, 1] + along[-1, 2] - along[b, 2], a, b) for a in range(1, len(path) - 2) for b in range(a + 1, len(path) - 1))
    to = np.diff(path[[0, a, b, -1]], axis=0)
    return to / np.hypot(*to.T)[:, None]


def hand_test(P, y, own, alike):
    """(weights, bias) of a logistic score on the raw shape numbers: own and other hands count the same, and of the others each
    letter, but for alike ({letter: how much more})."""
    X = np.concatenate([cs.featurize(Q, 'both')[:, SHAPE] for Q in (P, cs.variants(P, COPIES, 7))])
    y, own = np.tile(y, COPIES + 1), cl.A24.index(own)
    good, others = y == own, sorted(set(y.tolist()) - {own})
    share = {a: alike.get(cl.A24[a], 1) for a in others}
    counts = np.where(good, .5 / good.mean(), 0)
    for a in others:
        counts[y == a] = .5 * len(y) * share[a] / sum(share.values()) / (y == a).sum()
    m, s = X.mean(0), X.std(0) + 1e-6
    X, pull, w = np.c_[(X - m) / s, np.ones(len(X))], np.append(np.ones(X.shape[1]), 1e-9), np.zeros(X.shape[1] + 1)
    for _ in range(40):  # Newton steps
        p = 1 / (1 + np.exp(-np.clip(X @ w, -30, 30)))
        step = np.linalg.solve((X * (counts * p * (1 - p))[:, None]).T @ X + np.diag(pull), X.T @ (counts * (p - good)) + pull * w)
        w -= np.clip(step, -2, 2)
        if np.abs(step).max() < 1e-6:
            break
    return w[:-1] / s, w[-1] - (w[:-1] / s * m).sum()


def moves_part(people, P, y, mean, spread):
    """The moves of a checker file. P and y are the hands and letters (places in A24) the net learnt; mean and spread its own."""
    def nums(v):
        return [float('%.6g' % x) for x in v]
    mean, spread = np.array(mean)[SHAPE], np.array(spread)[SHAPE]
    signs = []
    for s, at in SIGNS.items():
        dirs = np.mean([np.mean([strokes_of(track(m, at['point']), at['rough']) for m in p['moves'][s]], 0) for p in people.values()], 0)
        hands = [(at['own'], f) for p in people.values() for f in p['moves'][s]] + [x for p in people.values() for x in p['letters'] if x[1]]
        w, b = hand_test(np.concatenate([P] + [cf.hand_array(f) for _, f in hands]),
                         np.concatenate([y] + [np.full(len(f), cl.A24.index(a)) for a, f in hands]), at['own'], at['alike'])
        signs.append({'sign': s, 'point': at['point'], 'strokes': [nums(v / np.hypot(*v)) for v in dirs], **at['lines'],
                      'hand': {'weights': nums(w * spread), 'bias': nums([b + (w * mean).sum()])[0]}})  # in the file's own scale
    return dict(RULE, signs=signs)


def seen_at(frames, fps, r):
    """The frames a camera of that speed would have given, at uneven gaps."""
    t = np.array([f['t'] for f in frames], float)
    at = t[0] + np.cumsum(r.uniform(.6, 1.4, int((t[-1] - t[0]) / 1000 * fps * 2) + 5)) * 1000 / fps - 1000 / fps * r.random()
    return [frames[i] for i in np.unique(np.searchsorted(t, at[at <= t[-1]]))]


def main(argv):
    n = load_numbers()
    old, new = cs.load(argv[0], argv[1], n), cl.load_new(argv[0], n)
    P, y, calib = cl.everything(old, new)
    net, line = cl.net(P, y, calib, cl.PAIRS24)
    people, file, r = load_people(load_moves(argv[0]), argv[2], n), json.loads(net_text(net, line, cl.A24)), np.random.default_rng(3)
    for out, person in people.items():
        if not person['all']:
            continue
        entries = entries_of(dict(file, moves=moves_part({w: p for w, p in people.items() if w != out}, P, y, file['mean'], file['spread'])))
        for s in SIGNS:
            tried = {True: [], False: []}
            for signed, frames in person['all']:
                if signed == s and frames[-1]['t'] - frames[0]['t'] > 3000:
                    continue  # the letter's whole span: its moves are tried by themselves
                tried[signed == s] += [judge(entries[s], seen_at(frames, fps, r), n, entries)['kind'] == 'matched' for fps in (9, 12, 15, 30) for _ in range(3)]
            print('%s without %s: right %d of %d, other signs %d of %d' % (s[-1].upper(), out, sum(tried[True]), len(tried[True]), sum(tried[False]), len(tried[False])))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
