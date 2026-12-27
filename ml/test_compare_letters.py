"""Tests of ml/compare_letters.py on made hands (SC-ALPHABET-1). Usage: python -B ml/test_compare_letters.py (numpy)"""
import sys
import unittest
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import compare_letters as cl  # noqa: E402
import compare_smarter as cs  # noqa: E402


def cell(n=24):
    return np.full(n, 60.0), np.zeros((n, n + 1)), np.append(np.full(n, 60.0), 0)


class Letters(unittest.TestCase):
    def test_24_letters_and_the_place_of_todays_21(self):
        self.assertEqual(len(cl.A24), 24)
        self.assertEqual([cl.A24[i] for i in cl.AT], cs.ASKED)
        self.assertEqual(sorted(set(cl.A24) - set(cs.ASKED)), ['sign-e', 'sign-g', 'sign-t'])
        self.assertTrue(set(cl.pairs_of(cl.GROUPS24, cl.A24)) >= {(cl.A24.index(a), cl.A24.index(b)) for a, b in
                        [('sign-e', 'sign-s'), ('sign-t', 'sign-n'), ('sign-g', 'sign-q')]})

    def test_a_net_of_21_never_accepts_a_letter_it_does_not_know(self):
        good = cl.wide(lambda P: np.ones((len(P), 21), dtype=bool))(np.zeros((3, 21, 3)))
        self.assertEqual(good.shape, (3, 24))
        self.assertEqual(sorted(np.flatnonzero(~good[0])), [cl.A24.index(s) for s in cl.NEW])

    def test_the_21_of_a_24_tally(self):
        right, wrong, total = cell()
        e, a, s = (cl.A24.index('sign-' + c) for c in 'eas')
        right[e], wrong[a, e], wrong[a, s], wrong[a, 24] = 7, 9, 4, 2
        r, w, t = cl.of_21((right, wrong, total))
        self.assertEqual((r.shape, w.shape, t.shape), ((21,), (21, 22), (22,)))
        self.assertEqual((7 in r, w.sum(), w[0, 21]), (False, 6, 2))

    def test_no_way_teaches_a_held_out_hand(self):
        def source(letters, mark):  # each hand carries its source: 0, 1, 2 the capture sets, 3 the Drive person
            k = np.moveaxis(np.arange(12) % 3 * np.ones((21, 3, 12)), 2, 0)
            return {'kP': k, 'ky': np.arange(12) // 4 % letters, 'kset': np.array(list(cs.SETS) * 4), 'dP': np.full((4, 21, 3), 3.0),
                    'dy': np.arange(4) % letters, 'dhalf': np.array([False, False, True, True]), 'drive': [(mark, 3)],
                    'stills': [(mark, i, q) for i, q in enumerate(cs.SETS)]}
        old, new = source(21, 'sign-a'), source(3, 'sign-e')
        P, y, calib = cl.everything(old, new)  # what the exporter teaches
        self.assertEqual((len(P), {len(q) for q in calib}, {cl.A24.index(s) for s in cl.NEW} <= set(y)), (32, {32}, True))
        for way in cs.WAYS + cl.BOTH:
            (P, y, calib), tries_old, tries_new = cl.taught(way, old, new, True)
            self.assertFalse({int(v) for v in P[:, 0, 0]} & {t for _, t in tries_old + tries_new}, way)
            self.assertEqual({len(q) for q in calib} | {len(y)}, {len(P)}, way)
            self.assertTrue({cl.A24.index(s) for s in cl.NEW} <= set(y), way)
            self.assertEqual(len(P), 2 * len(cl.taught(way, old, new, False)[0][0]), way)


class Bar(unittest.TestCase):
    def test_only_a_clear_loss_counts(self):
        a, b, i = cl.A24.index('sign-a'), cl.A24.index('sign-s'), cl.A24.index('sign-i')
        base = [cell()] * 5
        self.assertEqual(cl.clearly_worse(base, base), [])
        small = cell()
        small[0][i] -= 5  # 8 points
        self.assertEqual(cl.clearly_worse(base, [small] * 5), [])
        self.assertEqual(cl.clearly_worse(base, [small] * 4 + [cell()]), [])
        lost = cell()
        lost[0][i] -= 6
        self.assertEqual(cl.clearly_worse(base, [lost] * 5), ['I accepts 100% > 90%'])
        self.assertEqual(cl.clearly_worse(base, [lost] + [cell()] * 4), [], 'one unlucky training run is not a loss')
        fooled = cell()
        fooled[1][a, b] += 6
        self.assertEqual(cl.clearly_worse(base, [fooled] * 5), ['A lets in S 0% > 10%'])

    def test_new_letters_are_not_present_letters(self):
        t, n = cl.A24.index('sign-t'), cl.A24.index('sign-n')
        new = cell()
        new[0][t], new[1][n, t] = 0, 60
        self.assertEqual(cl.clearly_worse([cell()] * 5, [new] * 5), [])


if __name__ == '__main__':
    unittest.main()
