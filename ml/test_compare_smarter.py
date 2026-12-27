"""Tests of ml/compare_smarter.py on made hands (SC-SMARTER-1). Usage: python -B ml/test_compare_smarter.py (numpy)"""
import sys
import unittest
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import compare_smarter as cs  # noqa: E402
from judge import entries_of, frame_test  # noqa: E402

N = {'tooDarkBelow': 0.15, 'edgeMargin': 0.02, 'tooFarBelow': 0.1}


def hand(seed):
    """A made hand: 21 points, wrist at 0, middle knuckle one palm length away."""
    r = np.random.default_rng(seed)
    P = np.cumsum(r.normal(0, 0.25, (21, 3)), axis=0)
    P -= P[0]
    P[9] = (0, -1, 0)
    return P


def marks(pattern, fps):
    """'1' a good frame, '0' a bad one, at fps."""
    return np.arange(len(pattern)) * 1000 / fps, np.array([c == '1' for c in pattern])


def frames(P, aspect, n=4, side='right'):
    pts = P * 0.2
    return [{'t': i * 33.0, 'light': 0.5, 'aspect': aspect, 'hands': [{'side': side, 'points': [
        [0.5 + x / aspect, 0.7 + y, z / aspect] for x, y, z in pts.tolist()]}]} for i in range(n)]


class Hold(unittest.TestCase):
    def test_strict_is_the_judges_hold(self):
        self.assertTrue(cs.held(*marks('1' * 31, 30), forgive=0))
        self.assertFalse(cs.held(*marks('1' * 15 + '0' + '1' * 25, 30), forgive=0))

    def test_forgiving_bridges_a_short_bad_run_at_every_rate(self):
        for fps in (10, 15, 24, 30, 60):
            half = round(0.6 * fps) + 1
            bad = max(1, int(0.1 * fps))
            t, g = marks('1' * half + '0' * bad + '1' * half, fps)
            self.assertTrue(cs.held(t, g, forgive=250), fps)
            self.assertFalse(cs.held(t, g, forgive=0), fps)

    def test_forgiving_still_refuses(self):
        self.assertFalse(cs.held(*marks('1' * 20 + '0' * 12 + '1' * 20, 30), forgive=250), 'a 400 ms break')
        self.assertFalse(cs.held(*marks('10' * 60, 30), forgive=250), 'every second frame bad')
        self.assertFalse(cs.held(*marks('1' * 20, 30), forgive=250), 'shorter than the hold')
        self.assertFalse(cs.held(*marks('1', 30), forgive=250), 'one frame')
        self.assertFalse(cs.held(np.array([0.0, 1200.0]), np.array([True, True]), forgive=250), 'two frames, a long gap')


class Variants(unittest.TestCase):
    def test_deterministic_and_the_input_is_untouched(self):
        P = np.stack([hand(1), hand(2)])
        keep = P.copy()
        a, b = cs.variants(P, 3, 7), cs.variants(P, 3, 7)
        np.testing.assert_array_equal(a, b)
        np.testing.assert_array_equal(P, keep)
        self.assertEqual(a.shape, (6, 21, 3))
        self.assertGreater(np.abs(a[:2] - P).max(), 0.01)

    def test_a_variant_is_a_normalised_hand(self):
        V = cs.variants(np.stack([hand(1)]), 20, 7)
        np.testing.assert_allclose(V[:, 0], 0, atol=1e-9)
        np.testing.assert_allclose(np.hypot(V[:, 9, 0], V[:, 9, 1]), 1, atol=1e-9)

    def test_turn(self):
        T = cs.turned(np.stack([hand(1)]), 10)
        self.assertAlmostEqual(np.degrees(np.arctan2(T[0, 9, 0], -T[0, 9, 1])), 10)
        np.testing.assert_allclose(cs.turned(T, -10)[0], hand(1), atol=1e-9)

    def test_only_the_training_hands_get_variants(self):
        seen = []
        real = cs.variants
        cs.variants = lambda P, k, seed: (seen.append(P.copy()), real(P, k, seed))[1]
        try:
            train, test = np.stack([hand(i) for i in range(6)]), np.stack([hand(9)])
            keep = test.copy()
            m = cs.train('logistic', 'raw', True, train, np.array([0, 1] * 3))
            cs.score(m, test)
        finally:
            cs.variants = real
        self.assertEqual(len(seen), 1)
        np.testing.assert_array_equal(seen[0], train)
        np.testing.assert_array_equal(test, keep)


class Devices(unittest.TestCase):
    def setUp(self):
        self.take = cs.take_of(frames(hand(1), 1.5, 120), N)

    def test_rate_only_keeps_real_frames_with_uneven_gaps(self):
        for fps in (10, 15, 24, 30):
            t = cs.at_rate(self.take, fps, np.random.default_rng(1))
            gaps = np.diff(t['t'])
            self.assertTrue(np.all(gaps > 0))
            self.assertAlmostEqual(1000 / gaps.mean(), fps, delta=0.15 * fps)
            self.assertGreater(gaps.std(), 0.1 * gaps.mean())
            self.assertEqual(len(t['P']), int(t['ok'].sum()))

    def test_dropped_frames_have_no_hand(self):
        t = cs.dropped(self.take, 0.2, np.random.default_rng(1))
        self.assertEqual(len(t['t']), len(self.take['t']))
        self.assertLess(t['ok'].sum(), self.take['ok'].sum())
        self.assertEqual(len(t['P']), int(t['ok'].sum()))

    def test_picture_shape_leaves_the_numbers_alike(self):
        for a in (4 / 3, 16 / 9, 3 / 4, 9 / 16):
            f = cs.in_shape(frames(hand(1) * 0.5, 1.5), a)
            self.assertAlmostEqual(f[0]['aspect'], a)
            np.testing.assert_allclose(cs.take_of(f, N)['P'], cs.take_of(frames(hand(1) * 0.5, 1.5), N)['P'], atol=1e-6)


class Models(unittest.TestCase):
    def data(self):
        r = np.random.default_rng(3)
        base = [hand(i) for i in range(4)]
        P = np.stack([base[i % 4] + r.normal(0, 0.03, (21, 3)) for i in range(80)])
        P[:, 0] = 0
        return P, np.arange(80) % 4

    def test_every_matcher_names_made_hands_and_repeats(self):
        P, y = self.data()
        for matcher in cs.MATCHERS:
            for feat in cs.FEATURES:
                m = cs.train(matcher, feat, False, P[:60], y[:60])
                S = cs.score(m, P[60:])
                self.assertEqual(S.shape, (20, 4))
                self.assertGreaterEqual((S.argmax(1) == y[60:]).mean(), 0.9, (matcher, feat))
                np.testing.assert_array_equal(S, cs.score(cs.train(matcher, feat, False, P[:60], y[:60]), P[60:]))

    def test_a_letter_missing_from_one_set_does_not_move_the_line(self):
        P, y = self.data()
        half = np.arange(80) < 40
        full = [half, ~half]
        gone = [half & (y != 3), ~half]  # the first set never shows letter 3
        for matcher in cs.MATCHERS:
            keep = half & (y == 3)
            m, t = cs.fitted(matcher, 'raw', False, P[~keep], y[~keep], [q[~keep] for q in gone], [(0, 1)])
            self.assertLess(t, 1, matcher)
            self.assertLessEqual(t, cs.fitted(matcher, 'raw', False, P, y, full, [(0, 1)])[1] + 0.1, matcher)

    def test_the_line_keeps_false_accepts_under_the_target(self):
        S = np.array([[.9, .1], [.8, .2], [.7, .3], [.6, .4]])  # frame 3 is letter 1, called letter 0 at 0.7
        y = np.array([0, 0, 1, 0])
        t = cs.line(S, y, [(0, 1), (1, 0)])
        self.assertGreater(t, .7)
        self.assertLessEqual(t, .8)
        self.assertEqual(cs.line(np.array([[.9, .1], [.1, .9]]), np.array([0, 1]), [(0, 1), (1, 0)]), cs.LINES[0])


class Unseen(unittest.TestCase):
    def test_no_way_gives_a_test_hand_to_the_training(self):
        # each hand carries its source: 0, 1, 2 the capture sets, 3 the Drive person
        kset = np.array(list(cs.SETS) * 4)
        d = {'kP': np.arange(12) % 3 * np.ones((21, 3, 12)), 'ky': np.zeros(12, int), 'kset': kset,
             'dP': np.full((4, 21, 3), 3.0), 'dy': np.zeros(4, int), 'dhalf': np.array([False, False, True, True]),
             'drive': [('sign-a', 3)], 'stills': [('sign-a', i, q) for i, q in enumerate(cs.SETS)]}
        d['kP'] = np.moveaxis(d['kP'], 2, 0)
        for way in cs.WAYS:
            P, y, calib, tries = cs.way_of(way, d)
            self.assertFalse({int(v) for v in P[:, 0, 0]} & {t for _, t in tries}, way)
            self.assertEqual({len(q) for q in calib} | {len(y)}, {len(P)}, way)
        for i, q in enumerate(cs.SETS):
            P, y, calib = cs.both_but(q, d)
            self.assertEqual({int(v) for v in P[:, 0, 0]}, {0, 1, 2, 3} - {i})
            self.assertEqual((sum(c.astype(int) for c in calib) == 1).all(), True)
        self.assertEqual(len(cs.both_but(None, d)[0]), 16)

    def test_strict_tally_is_the_judges_hold(self):
        from judge import HOLD_START, hold_step
        r = np.random.default_rng(4)
        for _ in range(200):
            t, g = marks(''.join(r.choice(['1', '0'], 60, p=[.95, .05])), 30)
            run = HOLD_START
            for ti, gi in zip(t, g):
                run = hold_step(run, {'t': ti, 'good': bool(gi)}, cs.HOLD_MS)
            self.assertEqual(cs.held(t, g), run['passedAt'] is not None)


class Shipped(unittest.TestCase):
    def test_the_shipped_file_row_judges_as_the_judge_does(self):
        file = cs.read_json(cs.HERE.parent / 'shared/models/checker.json')
        good, forgive = cs.shipped_file()
        self.assertEqual(forgive, file['hold']['forgiveMs'])
        self.assertEqual(len(good(np.stack([hand(1)]))[0]), len(cs.ASKED))  # the file may hold more letters: E, G and T (SC-ALPHABET-1)
        entries, made = entries_of(file), [frames(hand(i) * (1, 1, 0.3), 1, 1)[0] for i in range(400)]
        n = dict(N, edgeMargin=-9)  # these made hands may leave the picture
        want = [[frame_test(entries[s], n)(f)['good'] for s in cs.ASKED] for f in made]
        self.assertTrue(20 < np.sum(want) < 380, np.sum(want))  # both answers are well tried
        np.testing.assert_array_equal(good(cs.cf.hand_array(made)), want)


class Gate(unittest.TestCase):
    def test_pick_needs_every_condition(self):
        good = {'accept': .8, 'reject': .99, 'alike': .97, 'worst': .96}
        base = {'plain': {'accept': .5, 'reject': .99, 'alike': .99}, 'fps 10': {'accept': .5, 'reject': .99, 'alike': .99}}
        self.assertEqual(cs.faults({'plain': good, 'fps 10': good}, base), [])
        self.assertTrue(cs.faults({'plain': good, 'fps 10': dict(good, reject=.94)}, base))
        self.assertTrue(cs.faults({'plain': good, 'fps 10': dict(good, alike=.94)}, base))
        self.assertTrue(cs.faults({'plain': good, 'fps 10': dict(good, worst=.94)}, base), 'one letter lets wrong signs in')
        self.assertTrue(cs.faults({'plain': good, 'fps 10': dict(good, accept=.4)}, base), 'worse than shipped on one device')
        self.assertTrue(cs.faults({'plain': good, 'fps 10': dict(good, accept=.5)}, {'plain': base['plain'], 'fps 10': base['fps 10']}),
                        'passes only at the plain rate')

    def test_a_forgiving_candidate_is_held_to_the_forgiving_recipe(self):
        cells = {'shipped recipe': 'strict', 'shipped recipe, forgiving hold': 'forgiving'}
        self.assertEqual(cs.base_of('net/raw/plain/forgiving', cells), 'forgiving')
        self.assertEqual(cs.base_of('net/raw/plain/strict', cells), 'strict')

    def test_the_worst_pair_is_found_under_any_condition_and_outside_the_groups(self):
        n = len(cs.ASKED)
        right, total = np.zeros(n), np.append(np.full(n, 10.0), 0)
        calm, bad = np.zeros((n, n + 1)), np.zeros((n, n + 1))
        b, f = cs.ASKED.index('sign-b'), cs.ASKED.index('sign-f')
        calm[0, 1], bad[b, f] = 2, 7
        self.assertEqual(cs.worst_pair({'plain': (right, calm, total), 'fps 10': (right, bad, total)}), 'asked B signed F 7/10 (fps 10)')
        self.assertEqual(cs.worst_pair({'plain': (right, np.zeros((n, n + 1)), total)}), 'none')

    def test_a_letter_with_no_try_is_left_out_of_the_rates(self):
        n = len(cs.ASKED)
        right, wrong, total = np.full(n, 10.0), np.zeros((n, n + 1)), np.append(np.full(n, 10.0), 0)
        q, p = cs.ASKED.index('sign-q'), cs.ASKED.index('sign-p')
        right[q] = total[q] = 0
        wrong[q, p] = 10  # asked Q, signed P: every try accepted
        c = cs.rates((right, wrong, total))
        self.assertEqual(c['accept'], 1)
        asked = [pair for pair in cs.PAIRS if pair[1] != q]
        self.assertAlmostEqual(c['alike'], 1 - 1 / len(asked))

    def test_groups_and_letters(self):
        self.assertEqual([cs.capture_set(g) for g in ('A/A_12', 'K/K12', 'B/1204', 'B/Image_3-1', 'A/A_1-2-')],
                         ['named', 'named', 'number', 'image', 'named'])
        self.assertFalse(set(cs.HELD_OUT) & set(cs.ASKED))
        self.assertEqual(len(cs.ASKED), 21)


if __name__ == '__main__':
    unittest.main()
