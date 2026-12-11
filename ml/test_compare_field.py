"""Checks of ml/compare_field.py on hand-made synthetic hands (RG-4; F-441, F-444; FR-41, FR-47, FR-49, NFR-10, NFR-11).

Usage: python -B ml/test_compare_field.py   (with numpy, from ml/requirements.txt; no real recording is read)
"""
import io
import json
import math
import sys
import tempfile
import unittest
from collections import Counter
from contextlib import redirect_stdout
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare_field as cf  # noqa: E402
from evaluate_field import digest  # noqa: E402
from judge import load_numbers  # noqa: E402

N = load_numbers()
BASES = [(-0.06, -0.04), (-0.03, -0.11), (0.0, -0.12), (0.03, -0.11), (0.06, -0.10)]  # thumb, then index to pinky
SHAPES = {'A': (0.2, 1, 1, 1, 1), 'B': (1, 0, 0, 0, 0), 'C': (0.4, 0.5, 0.5, 0.5, 0.5), 'K': (0, 0, 0, 1, 1),
          'idle': (0, 0.15, 0.15, 0.15, 0.15)}


def toy(shape, turn=0.0, wobble=0.0):
    """21 [x, y, z] of a right hand, wrist at the middle of the picture (y down). shape: each finger's bend, 0 straight up,
    1 curled toward the camera; turn: degrees around the wrist in the picture; wobble: a small change of every bend."""
    pts = [(0.0, 0.0, 0.0)]
    for (bx, by), bend in zip(BASES, SHAPES[shape]):
        x, y, z, a = bx, by, 0.0, 0.0
        pts.append((x, y, z))
        for _ in range(3):
            a += (bend + wobble) * math.pi / 3
            y -= 0.035 * math.cos(a)
            z -= 0.035 * math.sin(a)
            pts.append((x, y, z))
    c, s = math.cos(math.radians(turn)), math.sin(math.radians(turn))
    return [[0.5 + x * c - y * s, 0.5 + x * s + y * c, z] for x, y, z in pts]


def frames(points_list, step=100):
    return [{'t': i * step, 'light': 0.5, 'aspect': 1, 'hands': [{'side': 'right', 'points': p}]} for i, p in enumerate(points_list)]


def feats(shape, kind, turn=0.0, zw=1):
    return cf.featurize(cf.hand_array(frames([toy(shape, turn)])), kind, zw)[0]


def gap(a, b, kind, ta=0.0, tb=0.0):
    return float(np.linalg.norm(feats(a, kind, ta) - feats(b, kind, tb)))


class Features(unittest.TestCase):
    def test_c_turned_20_degrees_stays_c_once_aligned(self):
        # F-441: the stored C fails a 20 degree turn with today's raw features
        self.assertGreater(gap('C', 'C', 'raw', 0, 20), 0.3)
        for kind in ('aligned', 'joints'):
            self.assertLess(gap('C', 'C', kind, 0, 20), 1e-6, kind)

    def test_k_and_p_differ_only_by_direction(self):
        # P is K pointing down: full alignment and joint shape lose it; a bound or the palm direction keeps it
        self.assertLess(gap('K', 'K', 'aligned', 0, 180), 1e-6)
        self.assertLess(gap('K', 'K', 'joints', 0, 180), 1e-6)
        for kind in ('bounded', 'aligned+palm', 'joints+palm', 'raw'):
            self.assertGreater(gap('K', 'K', kind, 0, 180), 0.5, kind)

    def test_bounded_turns_at_most_15_degrees(self):
        self.assertLess(gap('C', 'C', 'bounded', 0, 15), 1e-6)
        self.assertGreater(gap('C', 'C', 'bounded', 0, 30), 0.1)

    def test_z_weight_zero_drops_depth(self):
        p = cf.hand_array(frames([toy('A')]))
        self.assertTrue(np.all(cf.featurize(p, 'raw', 0).reshape(21, 3)[:, 2] == 0))
        self.assertTrue(np.any(cf.featurize(p, 'raw', 1).reshape(21, 3)[:, 2] != 0))

    def test_zero_bone_reads_as_straight(self):
        p = cf.hand_array(frames([toy('B')]))
        p[0, 2] = p[0, 1]  # thumb's first bone of length 0
        self.assertTrue(np.all(np.isfinite(cf.featurize(p, 'joints', 1))))
        self.assertAlmostEqual(float(cf.featurize(p, 'joints', 1)[0, 0]), math.pi)

    def test_feature_order_is_fixed(self):
        self.assertEqual([cf.featurize(cf.hand_array(frames([toy('A')])), k, 1).shape[1] for k in cf.FEATURES],
                         [63, 63, 63, 69, 20, 26])


def model(matcher, kind='joints', shapes=('A', 'B', 'C'), per=6):
    pts = [toy(s, turn=t, wobble=w) for s in shapes for t, w in zip(np.linspace(-8, 8, per), np.linspace(-0.04, 0.04, per))]
    labels = [s for s in shapes for _ in range(per)]
    return cf.fit(kind, 1, matcher, cf.hand_array(frames(pts)), labels)


class Matchers(unittest.TestCase):
    def test_each_matcher_names_the_right_class(self):
        for m in cf.MATCHERS:
            mod = model(m)
            bad, win = cf.score(mod, cf.hand_array(frames([toy('A', 3), toy('B', -3), toy('C', 5)])))
            self.assertEqual([mod['classes'][i] for i in win], ['A', 'B', 'C'], m)
            self.assertTrue(np.all(bad[np.arange(3), win] <= bad.min(1) + 1e-12) or m == '3nn', m)

    def test_z_weight_survives_the_scales(self):
        # each feature's spread is divided out, so a z weight before scaling alone would cancel
        q = cf.hand_array(frames([toy('A', 5), toy('C', -5)]))
        bad = {z: cf.score(model('1nn', 'raw', per=4) if z == 1 else
                           cf.fit('raw', z, '1nn', *self.fit_rows()), q)[0] for z in (1, 0.5)}
        self.assertFalse(np.allclose(bad[1], bad[0.5]))

    def fit_rows(self):
        pts = [toy(s, turn=t, wobble=w) for s in ('A', 'B', 'C') for t, w in zip(np.linspace(-8, 8, 4), np.linspace(-0.04, 0.04, 4))]
        return cf.hand_array(frames(pts)), [s for s in ('A', 'B', 'C') for _ in range(4)]

    def test_three_nearest_tie_goes_to_the_nearest_class(self):
        d = np.array([[0.3, 0.1, 0.2, 9.0]])
        self.assertEqual(cf.vote(d, np.array([0, 1, 2, 0]), 3), [1])
        self.assertEqual(cf.vote(np.array([[0.1, 0.2, 0.3, 0.15]]), np.array([0, 1, 1, 0]), 3), [0])

    def test_logistic_is_deterministic(self):
        a, b = model('logistic'), model('logistic')
        self.assertTrue(np.array_equal(a['W'], b['W']))

    def test_scales_come_from_fit_rows_only(self):
        mod = model('1nn')
        x = cf.featurize(cf.hand_array(frames([toy(s, turn=t, wobble=w) for s in ('A', 'B', 'C')
                                                 for t, w in zip(np.linspace(-8, 8, 6), np.linspace(-0.04, 0.04, 6))])), 'joints', 1)
        self.assertTrue(np.allclose(mod['mean'], x.mean(0)))


def take(shape, n=8, turn=0.0, wobble=0.0):
    return frames([toy(shape, turn, wobble + 0.01 * (i % 3)) for i in range(n)])


class Tries(unittest.TestCase):
    def setUp(self):
        self.mod = model('1nn')
        self.thr = cf.calibrate(self.mod, {'A': [take('A', turn=4)], 'B': [take('B', turn=-4)], 'C': [take('C', turn=2)]}, N)

    def judge(self, letter, fr):
        return cf.judge_take(self.mod, self.thr, letter, cf.take_arrays(fr, N))

    def test_correct_try_matched_and_look_alike_refused(self):
        self.assertEqual(self.judge('A', take('A', turn=4)), 'matched')
        self.assertEqual(self.judge('A', take('C', turn=2)), 'not-matched')

    def test_no_sign_is_cant_see_not_a_reject(self):
        self.assertEqual(self.judge('A', [{'t': i * 100, 'light': 0.5, 'hands': []} for i in range(5)]), 'cant-see')

    def test_idle_hand_is_refused(self):
        for letter in ('A', 'B', 'C'):
            self.assertEqual(self.judge(letter, take('idle')), 'not-matched', letter)

    def test_a_good_run_shorter_than_the_hold_is_refused(self):
        fr = take('A', turn=4)
        for f in fr[1::2]:
            f['hands'] = []  # every other frame lost: no run lasts
        self.assertEqual(self.judge('A', fr), 'not-matched')

    def test_letter_with_no_margin_is_left_out(self):
        thr = cf.calibrate(self.mod, {'A': [take('C', turn=2)]}, N)  # a take that is really C cannot calibrate A
        self.assertIsNone(thr['A'])
        self.assertEqual(cf.judge_take(self.mod, thr, 'A', cf.take_arrays(take('A'), N)), 'not-matched')


def path_take(xs, ys):
    out = []
    for i, (x, y) in enumerate(zip(xs, ys)):
        pts = [[px + x, py + y, pz] for px, py, pz in toy('B')]
        out.append({'t': i * 100, 'light': 0.5, 'aspect': 1, 'hands': [{'side': 'right', 'points': pts}]})
    return out


class Rates(unittest.TestCase):
    def test_left_out_letter_fails_accept_and_leaves_reject(self):
        cells = {('A', 'correct'): Counter({'matched': 1}), ('A', 'wrong'): Counter({'not-matched': 4}),
                 ('B', 'correct'): Counter({'not-matched': 1}), ('B', 'wrong'): Counter({'not-matched': 4})}
        thr = {'A': {'cutoff': 1, 'gap': 1, 'holdMs': 1}, 'B': None}
        self.assertEqual(cf.macro(cells, ['A', 'B', 'C'], 'correct', thr), (0.5, 2))
        self.assertEqual(cf.macro(cells, ['A', 'B', 'C'], 'wrong', thr), (1.0, 1))
        self.assertEqual(cf.pooled(cells, ['A', 'B', 'C'], 'wrong', thr), (4, 4))


class Moves(unittest.TestCase):
    J = path_take(np.r_[np.zeros(6), np.linspace(0, -0.1, 6)], np.r_[np.linspace(0, 0.15, 6), np.full(6, 0.15)])

    J2 = path_take(np.r_[np.zeros(6), np.linspace(0, -0.12, 6)], np.r_[np.linspace(0, 0.14, 6), np.full(6, 0.14)])

    def test_stationary_j_is_refused(self):
        ref = cf.move_ref([self.J2], [self.J], N)
        self.assertEqual(cf.move_try(ref, path_take(np.zeros(12), np.zeros(12)), N), 'not-matched')

    def test_wrong_direction_is_refused_and_own_path_matched(self):
        ref = cf.move_ref([self.J2], [self.J], N)
        self.assertEqual(cf.move_try(ref, self.J, N), 'matched')
        self.assertEqual(cf.move_try(ref, self.J[::-1], N), 'not-matched')

    def test_no_fit_take_sets_no_line(self):
        ref = cf.move_ref([], [self.J], N)
        self.assertIsNone(ref['line'])
        self.assertEqual(cf.move_try(ref, self.J, N), 'not-matched')


class Sources(unittest.TestCase):
    """The data gate: refusals first (security: sensitive)."""

    def write(self, rows_spec):
        tmp = Path(tempfile.mkdtemp())
        (tmp / 'checker').mkdir()
        (tmp / 'formcheck').mkdir()
        rows = []
        for i, (folder, claim, split, signer, extra) in enumerate(rows_spec):
            rec = {'version': 1, 'hands': claim, 'sign': 'sign-a', 'take': i + 1, 'fps': 0,
                   'frames': [{**f, 't': f['t'] + i} for f in take('A', 2)]}
            ref = '%s/sign-a.%d.%s.hands.json' % (folder, i + 1, claim)
            (tmp / ref).write_text(json.dumps(rec), 'utf-8')
            rows.append({'signerKey': signer, 'sourceGroup': 'g%d' % i, 'takeId': ref, 'intervalMs': [0, 1],
                         'digest': digest(rec['frames']), 'split': split, 'device': 'd', 'requestedSign': 'sign-a',
                         'performedSign': 'sign-a', 'intent': 'correct', 'recordingRef': ref, **extra})
        (tmp / 'manifest.json').write_text(json.dumps(rows), 'utf-8')
        return tmp

    def load(self, tmp):
        return cf.load_sources(tmp / 'manifest.json', tmp / 'checker')

    def test_clean_sources_load(self):
        tmp = self.write([('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'd', {})])
        fit, cal, skipped, claims = self.load(tmp)
        self.assertEqual((len(fit['sign-a']), len(cal['sign-a']), skipped, claims), (1, 1, 0, ['os2c-drive', 'os2c-kaggle']))

    def test_rows_outside_the_build_folder_or_flagged_stay_out(self):
        tmp = self.write([('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'd', {}),
                          ('formcheck', 'os2c-kaggle', 'fit', 'k', {}),
                          ('checker', 'os2c-kaggle', 'fit', 'k', {'formCheck': 'OS-2b'})])
        fit, cal, skipped, _ = self.load(tmp)
        self.assertEqual((len(fit['sign-a']), skipped), (1, 2))

    def test_wrong_intent_fit_row_is_left_out(self):
        tmp = self.write([('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'd', {}),
                          ('checker', 'os2c-kaggle', 'fit', 'k', {'requestedSign': 'sign-b', 'intent': 'wrong'})])
        fit, cal, skipped, _ = self.load(tmp)
        self.assertEqual((len(fit['sign-a']), skipped), (1, 1))

    def test_refusals(self):
        cases = {
            'test split': [('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'test', 'd', {})],
            'unapproved claim': [('checker', 'internet-temp', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'd', {})],
            'signer in two splits': [('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'k', {})],
            'no calibration signer': [('checker', 'os2c-kaggle', 'fit', 'k', {})],
            'no static letter to fit': [('checker', 'os2c-kaggle', 'fit', 'k', {'requestedSign': 'sign-b', 'performedSign': 'idle',
                                                                                  'intent': 'wrong'}),
                                        ('checker', 'os2c-drive', 'calibration', 'd', {})],
            'changed digest': [('checker', 'os2c-kaggle', 'fit', 'k', {'digest': '0' * 64}),
                               ('checker', 'os2c-drive', 'calibration', 'd', {})],
        }
        for what, spec in cases.items():
            with self.assertRaises(ValueError, msg=what):
                self.load(self.write(spec))

    def test_build_folder_must_sit_in_the_manifest_folder(self):
        tmp = self.write([('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'd', {})])
        with self.assertRaises(ValueError):
            cf.load_sources(tmp / 'manifest.json', tmp.parent)

    def test_main_prints_no_names(self):
        tmp = self.write([('checker', 'os2c-kaggle', 'fit', 'secret-k', {}), ('checker', 'os2c-drive', 'calibration', 'secret-d', {})])
        out = io.StringIO()
        with redirect_stdout(out):
            code = cf.main([str(tmp / 'manifest.json'), str(tmp / 'checker')])
        self.assertEqual(code, 0)
        self.assertFalse((tmp / 'rg4-frozen.json').exists())  # outside ml/data/: never written
        for word in ('secret', 'g0', 'g1', 'hands.json', str(tmp)):
            self.assertNotIn(word, out.getvalue())

    def test_a_named_candidate_is_the_only_one_judged_and_frozen(self):
        # RG-5: the owner's pick (raw/z0/1nn) is frozen under its own name, never over rg4-frozen.json
        tmp = self.write([('checker', 'os2c-kaggle', 'fit', 'k', {}), ('checker', 'os2c-drive', 'calibration', 'd', {})])
        out = io.StringIO()
        with redirect_stdout(out):
            code = cf.main([str(tmp / 'manifest.json'), str(tmp / 'checker'), 'raw/z0/1nn'])
        lines = [l for l in out.getvalue().splitlines() if l.startswith('candidate ')]
        self.assertEqual((code, len(lines)), (0, 1))
        self.assertTrue(lines[0].startswith('candidate raw/z0/1nn '))
        self.assertIn('pick (named): raw/z0/1nn', out.getvalue())
        self.assertEqual(cf.frozen_file('raw/z0/1nn'), 'frozen-raw-z0-1nn.json')
        self.assertEqual(cf.frozen_file(None), 'rg4-frozen.json')
        for bad in ('raw/z2/1nn', 'raw/z0', '../x', 'raw/z0/1nn/'):
            with redirect_stdout(io.StringIO()):
                self.assertEqual(cf.main([str(tmp / 'manifest.json'), str(tmp / 'checker'), bad]), 2, bad)


if __name__ == '__main__':
    unittest.main()
