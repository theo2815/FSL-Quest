"""The signs that move, J and Z: what a version 3 checker holds of them (SC-ALPHABET-1; FR-41, FR-47). Local, offline development.

Usage: python -X utf8 ml/moves.py <manifest.json> <build folder>   (numpy, from ml/requirements.txt)

There is one cleared Drive take of each, by one person, and it shows its move twice. moves_part makes the checker's moves from
them: the path is the mean of the two, and the hand test is a logistic score on the 35 shape numbers that do not change with
the view, taught on the frames of the moves and their variants, with the still letter of the same hand (I for J, D for Z) on
their side, against all other still letters. Run as a script it writes nothing: it learns one repeat and tries the other, under
several cameras. That is one person's own hand twice, and the pass lines were set on it, so it never says that a new person
passes. The still takes it tries as wrong signs are among the hands it learnt from.
build_checker.py --net writes the checker. Only counts are printed.
"""
import json
import sys
from pathlib import Path
from unittest.mock import patch

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare_field as cf  # noqa: E402
import compare_letters as cl  # noqa: E402
import compare_smarter as cs  # noqa: E402
from build_checker import MOVE_SIGNS, net_text, read_recording, usable_frames  # noqa: E402
from evaluate_field import read_json  # noqa: E402
from features import path_from_frames  # noqa: E402
from judge import about_middle, entries_of, judge, load_numbers  # noqa: E402

# Of each sign: the point whose path is read, the still letter of the same hand, the seconds of its take that show the move,
# and the longest distance of a path. Of 30 tries under the cameras below, 0.16 passes J 30 times and 0.22 Z 27 to 30; the other
# move first passes as J at 0.20, and a D as Z at 0.24.
SIGNS = {'sign-j': (20, 'sign-i', ((1.1, 2.4), (3.6, 5.1)), 0.16), 'sign-z': (8, 'sign-d', ((0.55, 2.2), (4.2, 6.2)), 0.22)}
RULE = {'spansMs': [600, 900, 1300, 1800, 2400], 'gapMs': 400, 'minMove': 1, 'handLine': 0.5}
SHAPE = slice(40, 75)  # their place among the 81 numbers
COPIES = 8
# frames a second, noise in palm lengths, turn in degrees, stretch of the picture in x and y
CAMERAS = [(15, 0, 0, 1, 1), (10, 0, 0, 1, 1), (30, .005, 0, 1, 1), (15, .02, 0, 1, 1), (15, .005, 15, 1, 1), (15, .005, -15, 1, 1),
           (15, .005, 25, 1, 1), (15, .005, -25, 1, 1), (15, .005, 0, 1.35, 1), (15, .005, 0, 1, 1.35)]


def load_moves(manifest):
    """{sign: frames} of the one take of each."""
    folder = Path(manifest).resolve().parent
    rows = [r for r in read_json(Path(manifest)) if r.get('performedSign') in SIGNS and r.get('intent') == 'correct' and r['split'] == 'calibration']
    paths = [(folder / r['recordingRef']).resolve() for r in rows]
    if sorted(r['performedSign'] for r in rows) != sorted(MOVE_SIGNS) or not all(p.is_relative_to(folder) for p in paths):
        raise ValueError('not one take of each sign that moves, or a recording outside the manifest folder')
    return {r['performedSign']: read_recording(p)['frames'] for r, p in zip(rows, paths)}


def between(frames, part, before=0, after=0):
    t0 = frames[0]['t']
    return [f for f in frames if part[0] * 1000 - before <= f['t'] - t0 <= part[1] * 1000 + after]


def path_of(frames, point, parts, n):
    paths = [about_middle(path_from_frames(usable_frames(between(frames, p), n), point))[0] for p in parts]
    return about_middle(np.mean(paths, axis=0).tolist())[0]


def hand_of(frames, parts, own, P, y, mean, spread, n):
    """The hand test in the file's own scale: score = sigmoid(weights . (number - mean) / spread + bias)."""
    H = np.concatenate([cf.hand_array(usable_frames(between(frames, p), n)[::2]) for p in parts])
    H = np.concatenate([H, cs.variants(H, COPIES, 7)])
    shape = cs.featurize
    with patch.object(cs, 'featurize', lambda Q, feat: shape(Q, 'both')[:, SHAPE]):
        m = cs.train('logistic', 'both', True, np.concatenate([P, H]), np.append((y != own).astype(int), np.zeros(len(H), int)))
    w, b = m['W'][0][:, 0] / m['std'], m['W'][1][0]
    mean, spread = np.array(mean)[SHAPE], np.array(spread)[SHAPE]
    return w * spread, b + (w * (mean - m['mean'])).sum()


def moves_part(takes, P, y, mean, spread, n, repeats=(0, 1)):
    """The moves of a checker file. P and y are the hands and letters (places in A24) the net learnt; mean and spread its own."""
    def nums(v):
        return [float('%.6g' % x) for x in v]
    signs = []
    for s, (point, own, parts, line) in SIGNS.items():
        parts = [parts[i] for i in repeats]
        w, b = hand_of(takes[s], parts, cl.A24.index(own), P, np.asarray(y), mean, spread, n)
        signs.append({'sign': s, 'point': point, 'path': [nums(p) for p in path_of(takes[s], point, parts, n)], 'passLine': line,
                      'hand': {'weights': nums(w), 'bias': nums([b])[0]}})
    return dict(RULE, signs=signs)


def seen_by(frames, camera, r):
    """The take as another camera sees it: real frames only, at uneven gaps. It stands only as far back as the hand needs to
    stay in the picture."""
    fps, noise, deg, wide, high = camera
    t = np.array([f['t'] for f in frames], float)
    at = t[0] + np.cumsum(r.uniform(.5, 1.5, 600) * 1000 / fps)
    some, turn = [frames[i] for i in np.unique(np.searchsorted(t, at[at < t[-1]]))], np.radians(deg)
    points = []
    for f in some:
        for h in f['hands']:
            p = np.array(h['points']) * [f.get('aspect', 1), 1, f.get('aspect', 1)]
            p += r.normal(0, noise, p.shape) * np.hypot(*(p[9] - p[0])[:2])
            points.append(np.column_stack([p[:, :2] @ np.array([[np.cos(turn), np.sin(turn)], [-np.sin(turn), np.cos(turn)]]) * [wide, high], p[:, 2]]))
    if not points:
        return some
    every, a = np.concatenate(points)[:, :2], some[0].get('aspect', 1)
    low, box = every.min(0), np.ptp(every, axis=0)
    k = min(1, .94 * a / box[0], .94 / box[1])
    moved = iter([np.column_stack([((p[:, 0] - low[0] - box[0] / 2) * k + a / 2) / a, (p[:, 1] - low[1] - box[1] / 2) * k + .5, p[:, 2] * k / a]).tolist()
                  for p in points])
    return [dict(f, hands=[dict(h, points=next(moved)) for h in f['hands']]) for f in some]


def main(argv):
    n = load_numbers()
    old, new = cs.load(argv[0], argv[1], n), cl.load_new(argv[0], n)
    P, y, calib = cl.everything(old, new)
    net, line = cl.net(P, y, calib, cl.PAIRS24)
    takes, still = load_moves(argv[0]), old['drive'] + new['drive']
    file = json.loads(net_text(net, line, cl.A24))
    r = np.random.default_rng(3)
    for learnt in (0, 1):
        entries = entries_of(dict(file, moves=moves_part(takes, P, y, file['mean'], file['spread'], n, (learnt,))))
        for s, (_, _, parts, _) in SIGNS.items():
            other, wrong = between(takes[s], parts[1 - learnt], 600, 300), [(o, f) for o, f in list(takes.items()) + still if o != s]
            right, passed = 0, {}
            for camera in CAMERAS:
                right += judge(entries[s], seen_by(other, camera, r), n, entries)['kind'] == 'matched'
                for o, f in wrong:
                    passed[o] = passed.get(o, 0) + (judge(entries[s], seen_by(f, camera, r), n, entries)['kind'] == 'matched')
            print('%s learnt from repeat %d: its other repeat passes %d of %d; of %d wrong takes %d pass%s' % (
                s[-1].upper(), learnt + 1, right, len(CAMERAS), len(CAMERAS) * len(wrong), sum(passed.values()),
                ''.join(' %s %d' % (o[-1].upper(), k) for o, k in passed.items() if k)))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
