"""Tests of ml/moves.py on made hands and paths (SC-ALPHABET-1).
Usage: python -B ml/test_moves.py (numpy)"""
import json
import sys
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

PATHS = {'sign-j': [[0, 0], [0, 1], [-.4, 1]], 'sign-z': [[0, 0], [-1, 0], [-1, -1], [0, -1]]}  # made up: no FSL letter's path


def take(sign, still=False):
    """Seven seconds at 30 frames a second: the made hand of the sign's still letter, moving in the seconds of mv.SIGNS."""
    point, own, parts, _ = mv.SIGNS[sign]
    out = frames(hand(cl.A24.index(own)), 1, 210)
    corners = np.array(PATHS[sign], float)
    along = np.append(0, np.cumsum(np.hypot(*np.diff(corners, axis=0).T)))
    for i, f in enumerate(out):
        f['t'] = i * 1000 / 30
        share = 0
        for a, b in parts:
            if i / 30 >= a:
                share = min(1, (i / 30 - a) / (b - a)) if i / 30 <= b else 0
        at = [0 if still else .25 * np.interp(share * along[-1], along, corners[:, k]) for k in (0, 1)]
        for h in f['hands']:
            h['points'] = [[p[0] + at[0], p[1] + at[1], p[2]] for p in h['points']]
    every = np.concatenate([f['hands'][0]['points'] for f in out])[:, :2]
    off = .5 - (every.min(0) + every.max(0)) / 2  # in the middle of the picture
    for f in out:
        f['hands'][0]['points'] = [[p[0] + off[0], p[1] + off[1], p[2]] for p in f['hands'][0]['points']]
    return out


class Moves(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.y = np.repeat(np.arange(24), 6)
        cls.P = np.concatenate([np.repeat(hand(i)[None], 6, 0) for i in range(24)])
        cls.takes = {s: take(s) for s in mv.SIGNS}
        net = cs.train('net', 'both', True, cls.P, cls.y)
        cls.file = json.loads(bc.net_text(net, .5, cl.A24, lambda mean, spread: mv.moves_part(cls.takes, cls.P, cls.y, mean, spread, N)))

    def test_the_file_is_well_formed(self):
        self.assertEqual(bc.validate(self.file), [])
        self.assertEqual([m['sign'] for m in self.file['moves']['signs']], ['sign-j', 'sign-z'])

    def test_each_move_passes_as_itself_only_and_a_still_hand_never(self):
        entries = entries_of(self.file)
        for asked in mv.SIGNS:
            for signed in mv.SIGNS:
                self.assertEqual(judge(entries[asked], self.takes[signed], N, entries)['kind'] == 'matched', asked == signed, (asked, signed))
                self.assertEqual(judge(entries[asked], take(signed, still=True), N, entries), {'kind': 'not-matched', 'hint': 'slower'})

    def test_the_hand_score_in_the_files_scale_is_high_for_its_own_hand_alone(self):
        for m in self.file['moves']['signs']:
            own = cl.A24.index(mv.SIGNS[m['sign']][1])
            for i in range(24):
                x = np.array(net_features({'hands': [{'side': 'right', 'points': hand(i).tolist()}]}))[mv.SHAPE]
                z = ((x - np.array(self.file['mean'])[mv.SHAPE]) / np.array(self.file['spread'])[mv.SHAPE]) @ np.array(m['hand']['weights']) + m['hand']['bias']
                self.assertEqual(z > 0, i == own, (m['sign'], i))


if __name__ == '__main__':
    unittest.main()
