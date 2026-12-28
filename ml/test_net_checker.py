"""Tests of the version 3 exporter and of the plain Python judge against ml/compare_smarter.py, on made hands (SC-SMARTER-2a).
Usage: python -B ml/test_net_checker.py (numpy)"""
import json
import sys
import unittest
from pathlib import Path
from unittest import mock

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_checker as bc  # noqa: E402
import compare_smarter as cs  # noqa: E402
import judge  # noqa: E402
import stills as st  # noqa: E402
from features import net_features  # noqa: E402
from test_compare_smarter import N, frames, hand  # noqa: E402

LETTERS = ['sign-a', 'sign-b', 'sign-c']


def taught(seed=11):
    """A net of the comparison taught on three made hands."""
    P = np.repeat(np.stack([hand(i) for i in range(3)]), 10, axis=0)
    return cs.train('net', 'both', True, P, np.repeat(np.arange(3), 10), seed=seed), P


class Judge(unittest.TestCase):
    def test_the_features_are_the_comparisons(self):
        for seed in range(30):
            for side, aspect in (('right', 1), ('left', 9 / 16)):
                f = frames(hand(seed), aspect, 1, side)[0]
                want = cs.featurize(cs.cf.hand_array([f]), 'both')[0]
                np.testing.assert_allclose(net_features(f), want, atol=1e-9)

    def test_the_hold_is_the_comparisons(self):
        r, passed = np.random.default_rng(1), 0
        hold = {'holdMs': cs.HOLD_MS, 'forgiveMs': cs.FORGIVE_MS, 'minGood': cs.MIN_GOOD, 'goodShare': cs.GOOD_SHARE}
        for _ in range(3000):
            t = np.cumsum(r.uniform(0.4, 1.6, 50) * r.choice([33, 67, 100, 200])).round()
            good = r.random(50) < r.uniform(0.6, 1)
            run, at = judge.FORGIVING_START, None
            for k in range(50):
                run = judge.forgiving_step(run, {'t': t[k], 'good': good[k]}, hold)
                if at is None and cs.held(t[:k + 1], good[:k + 1], cs.FORGIVE_MS):
                    at = t[k]
            self.assertEqual(run['passedAt'], at)
            passed += at is not None
        self.assertTrue(500 < passed < 2500, passed)  # both answers are well tried


class Export(unittest.TestCase):
    def test_a_valid_file_with_the_nets_own_scores(self):
        m, P = taught()
        text = bc.net_text(m, 0.6, LETTERS)
        data = json.loads(text)
        self.assertEqual(bc.validate(data), [])
        self.assertEqual((data['letters'], data['passLine'], len(data['hidden']['weights'])), (LETTERS, 0.6, cs.HIDDEN))
        self.assertEqual(data['hold'], {'holdMs': 700, 'forgiveMs': 400, 'minGood': 5, 'goodShare': 0.5, 'leadMs': 2000})
        off, other = bc.net_drift(data, m, P)
        self.assertLess(off, 1e-4)
        self.assertEqual(other, 0)

    def test_drift_sees_another_net(self):
        m, P = taught()
        off, _ = bc.net_drift(json.loads(bc.net_text(taught(12)[0], 0.6, LETTERS)), m, P)
        self.assertGreater(off, 1e-4)

    def test_the_same_net_gives_the_same_text(self):
        self.assertEqual(bc.net_text(taught()[0], 0.6, LETTERS), bc.net_text(taught()[0], 0.6, LETTERS))


class Stills(unittest.TestCase):
    """What the net of ml/stills.py is taught (SC-STILL-1)."""
    P, y = np.repeat(np.stack([hand(i) for i in range(4)]), 10, axis=0), np.repeat(np.arange(4), 10)

    def test_the_scale_given_is_the_one_used(self):
        by = st.scale(self.P[:20])
        m = cs.train('net', 'both', True, self.P, self.y, scale=by)
        np.testing.assert_array_equal((m['mean'], m['std']), by)

    def test_a_hand_that_is_no_letter_scores_low_on_all_of_them(self):
        own = cs.score(cs.train('net', 'both', True, self.P, self.y, C=3), self.P)
        self.assertEqual(own.shape[1], 3)
        self.assertGreater(own[:10, 0].min(), .5)
        self.assertLess(own[30:].max(), .5)

    def test_a_mix_up_that_counts_twice_is_made_less(self):
        P, y = np.concatenate([self.P[:10], self.P[:10]]), np.repeat([0, 1], 10)  # the same hands with two names
        once, twice = (cs.score(cs.train('net', 'both', True, P, y, twice=t), P[:1])[0] for t in ((), [(0, 1)]))
        self.assertLess(twice[0], once[0] - .05)
        self.assertGreater(twice[1], once[1] - .05)

    def test_the_nets_are_averaged_and_a_score_of_the_line_is_one_half(self):
        by = st.scale(self.P)
        with mock.patch.multiple(st, NONE=3, TWICE=[]):
            m = st.net(self.P, self.y, by)
        nets = [cs.train('net', 'both', True, self.P, self.y, seed=seed, C=3, scale=by) for seed in (11, 111, 211)]

        def logit(s):
            return np.log(s / (1 - s))
        want = np.mean([logit(cs.score(x, self.P)) for x in nets], 0) - logit(st.LINE)
        np.testing.assert_allclose(logit(cs.score(m, self.P)), want, atol=1e-6)

    def test_of_a_signers_letter_only_the_middle_is_taught(self):
        f = frames(hand(1), 1, 1)[0]
        long = [dict(f, t=i * 50) for i in range(41)]  # 2 seconds
        people = {'drive': {}, 'web': {'spans': [(s, long) for s in ('sign-b', 'sign-j', 'sign-z')]}}
        P, y = st.with_signers(self.P[:1], np.array([5]), people, judge.load_numbers())
        # every other frame from 400 to 1600 ms, of Z from 200 to 1800; J is not taught here
        self.assertEqual(y.tolist(), [5] + [st.cl.A24.index('sign-b')] * 13 + [st.NONE] * 17)
        self.assertEqual(len(P), len(y))


if __name__ == '__main__':
    unittest.main()
