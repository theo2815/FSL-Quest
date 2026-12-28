"""Tests of ml/moves.py on made hands and strokes (SC-MOVE-1).
Usage: python -B ml/test_moves.py (numpy)"""
import json
import sys
import tempfile
import unittest
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_checker as bc  # noqa: E402
import compare_letters as cl  # noqa: E402
import compare_smarter as cs  # noqa: E402
import moves as mv  # noqa: E402
from features import net_features  # noqa: E402
from judge import entries_of, judge  # noqa: E402
from test_compare_smarter import N, frames, hand  # noqa: E402

PATHS = {'sign-j': [[0, 0], [.2, 1], [1, 1.2], [1.1, .6]], 'sign-z': [[0, 0], [-1, .1], [0, 1], [-1, 1]]}  # made up: no FSL letter's path


def take(sign, still=False, over=True):
    """Seven seconds at 30 frames a second: the made hand of the sign's still letter, moving in the seconds of mv.SIGNS. The palm
    of J turns over on the way (about the line from the wrist to the middle knuckle, which is upright in a made hand)."""
    point, own, parts = (mv.SIGNS[sign][k] for k in ('point', 'own', 'parts'))
    out = frames(hand(cl.A24.index(own)), 1, 210)
    corners = np.array(PATHS[sign], float)
    along = np.append(0, np.cumsum(np.hypot(*np.diff(corners, axis=0).T)))
    for i, f in enumerate(out):
        f['t'] = i * 1000 / 30
        share = 0
        for a, b in parts:
            if i / 30 >= a:
                share = min(1, (i / 30 - a) / (b - a)) if i / 30 <= b else 0
        at = [0 if still else .4 * np.interp(share * along[-1], along, corners[:, k]) for k in (0, 1)]
        a = np.pi * share * (over and not still and sign == 'sign-j')
        for h in f['hands']:  # the point goes the way, the hand comes with it
            p = np.array(h['points'])
            x, z = p[:, 0] - p[0, 0], p[:, 2] - p[0, 2]
            q = np.stack([x * np.cos(a) + z * np.sin(a), p[:, 1], z * np.cos(a) - x * np.sin(a)], 1)
            h['points'] = (q + [p[point, 0] + at[0] - q[point, 0], at[1], p[0, 2]]).tolist()
    every = np.concatenate([f['hands'][0]['points'] for f in out])[:, :2]
    off = .5 - (every.min(0) + every.max(0)) / 2  # in the middle of the picture
    for f in out:
        f['hands'][0]['points'] = [[p[0] + off[0], p[1] + off[1], p[2]] for p in f['hands'][0]['points']]
    return out


def signers(folder, takes, **cleared):
    """A signers folder of one made person: the takes one after the other, and a second of the letter A."""
    frames, spans, moves, off = [], [], [], 0
    for s, f in [*takes.items(), ('sign-a', globals()['frames'](hand(0), 1, 30))]:
        f = [dict(x, t=off + i * 1000 / 30) for i, x in enumerate(f)]
        spans.append({'sign': s, 'startMs': f[0]['t'], 'endMs': f[-1]['t']})
        moves += [{'sign': s, 'startMs': off + a * 1000, 'endMs': off + b * 1000} for a, b in mv.SIGNS.get(s, {'parts': ()})['parts']]
        frames, off = frames + f, off + 20000
    (Path(folder) / 'raw').mkdir()
    for name, data in (('raw/web-1.json', frames), ('web-1.spans.json', {'spans': spans, 'moves': moves}),
                       ('cleared.json', dict({'cleared': True, 'signers': {'web-1': {'edgeMs': 0}}}, **cleared))):
        (Path(folder) / name).write_text(json.dumps(data), 'utf-8')


class Moves(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.y = np.repeat(np.arange(24), 6)
        cls.P = np.concatenate([np.repeat(hand(i)[None], 6, 0) for i in range(24)])
        cls.takes = {s: take(s) for s in mv.SIGNS}
        with tempfile.TemporaryDirectory() as folder:
            signers(folder, cls.takes)
            cls.people = mv.load_people(cls.takes, folder, N)
        net = cs.train('net', 'both', True, cls.P, cls.y)
        cls.file = json.loads(bc.net_text(net, .5, cl.A24, lambda mean, spread: mv.moves_part(cls.people, cls.P, cls.y, mean, spread)))

    def test_the_file_is_well_formed(self):
        self.assertEqual(bc.validate(self.file), [])
        self.assertEqual([m['sign'] for m in self.file['moves']['signs']], ['sign-j', 'sign-z'])

    def test_only_cleared_signers_teach(self):
        self.assertEqual({w: [len(p['moves'][s]) for s in mv.SIGNS] for w, p in self.people.items()}, {'drive': [2, 2], 'web-1': [2, 2]})
        self.assertEqual([s for s, _ in self.people['web-1']['letters']], ['sign-a'])
        for no in (False, 'yes', None):
            with tempfile.TemporaryDirectory() as folder:
                signers(folder, self.takes, cleared=no)
                with self.assertRaisesRegex(ValueError, 'not cleared'):
                    mv.load_people(self.takes, folder, N)

    def test_a_side_that_is_wrong_for_a_moment_does_not_bend_the_path(self):
        frames = json.loads(json.dumps(self.people['drive']['moves']['sign-j'][0]))
        right = mv.track(frames, 20)
        frames[5]['hands'][0]['side'] = 'left'
        self.assertEqual(mv.track(frames, 20).tolist(), right.tolist())

    def test_each_move_passes_as_itself_only_and_a_still_hand_never(self):
        entries = entries_of(self.file)
        for asked in mv.SIGNS:
            for signed in mv.SIGNS:
                self.assertEqual(judge(entries[asked], self.takes[signed], N, entries)['kind'] == 'matched', asked == signed, (asked, signed))
                self.assertEqual(judge(entries[asked], take(signed, still=True), N, entries), {'kind': 'not-matched', 'hint': 'move'})
        self.assertEqual(judge(entries['sign-j'], take('sign-j', over=False), N, entries)['kind'], 'not-matched')  # the palm stays as it was

    def test_the_hand_score_in_the_files_scale_is_high_for_its_own_hand_alone(self):
        for m in self.file['moves']['signs']:
            own = cl.A24.index(mv.SIGNS[m['sign']]['own'])
            for i in range(24):
                x = np.array(net_features({'hands': [{'side': 'right', 'points': hand(i).tolist()}]}))[mv.SHAPE]
                z = ((x - np.array(self.file['mean'])[mv.SHAPE]) / np.array(self.file['spread'])[mv.SHAPE]) @ np.array(m['hand']['weights']) + m['hand']['bias']
                self.assertEqual(z > 0, i == own, (m['sign'], i))


if __name__ == '__main__':
    unittest.main()
