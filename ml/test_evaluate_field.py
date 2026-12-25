"""Checks of ml/evaluate_field.py on hand-made synthetic tries (RG-1; F-442, F-449; NFR-10, NFR-11, SR-17, FR-129).

Usage: python -B ml/test_evaluate_field.py   (standard library only; no real recording is read)
"""
import io
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import evaluate_field as ev  # noqa: E402
from judge import load_numbers  # noqa: E402

N = load_numbers()
EXAMPLES = {x['name']: x['input'] for p in ('hold-synthetic', 'reasons-synthetic')
            for x in json.loads((HERE.parent / ('shared/rules/signcheck/%s.json' % p)).read_text('utf-8'))['examples']}
A_POSE = EXAMPLES['hold-matches-inside-line-for-hold-time']['frames']  # sign-a's entry matches it
B_POSE = EXAMPLES['hold-look-alike-pose-not-matched']['frames']  # sign-b's entry matches it; sign-a's refuses it
NO_HAND = EXAMPLES['no-hand-frames-without-hands']['frames']
# sign-c is a stand-in letter with sign-b's numbers: an A pose asked as C is refused, so C is the one failing sign
CHECKER = {'sign-a': EXAMPLES['hold-matches-inside-line-for-hold-time']['checker'],
           'sign-b': {**EXAMPLES['hold-matches-inside-line-for-hold-time']['others']['sign-b'], 'lookAlikes': ['sign-a']}}
CHECKER['sign-c'] = {**CHECKER['sign-b'], 'lookAlikes': ['sign-b']}


class Rows:
    """Manifest rows and their frames; every try gets its own content (its times are moved by its number)."""

    def __init__(self):
        self.rows, self.frames, self.k = [], [], 0

    def add(self, pose, split='test', signer='s1', requested='sign-a', performed=None, intent='correct', device='d1',
            group=None, interval=(0, 3000), **change):
        self.k += 1
        frames = [{**f, 't': f['t'] + self.k} for f in pose]
        row = {'signerKey': signer, 'sourceGroup': group or 'g%d' % self.k, 'takeId': 't%d' % self.k,
               'intervalMs': list(interval), 'digest': ev.digest(frames), 'split': split, 'device': device,
               'requestedSign': requested, 'performedSign': performed or requested, 'intent': intent,
               'recordingRef': 'r%d.hands.json' % self.k}
        row.update(change)
        self.rows.append(row)
        self.frames.append(frames)
        return row

    def many(self, pose, tries, signers, **kw):
        for i in range(tries):
            self.add(pose, signer='s%d' % (i % signers + 1), device='d%d' % (i % 2 + 1), **kw)
        return self


def problems(r):
    return ev.integrity(r.rows, ev.digests_of(r.frames))


def report(r):
    return '\n'.join(ev.report(*ev.tally(r.rows, ev.answers_of(r.rows, r.frames, CHECKER, N), CHECKER)))


def private(test, out, rows):
    """No signer, source, take, digest, file name or device of any row is in the printed text."""
    words = set(out.replace('signers', '').replace('devices', '').split())
    for row in rows:
        for field in ('signerKey', 'sourceGroup', 'takeId', 'digest', 'recordingRef', 'device'):
            if isinstance(row.get(field), str):
                test.assertFalse(any(row[field].strip() and row[field].strip() in w for w in words), field)


class ManifestIntegrity(unittest.TestCase):
    def test_clean_manifest_passes(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='s1')
        r.add(A_POSE, split='calibration', signer='s2')
        r.add(A_POSE, signer='s3')
        r.add(B_POSE, signer='s3', performed='sign-b', intent='wrong')
        self.assertEqual(problems(r), [])

    def test_signer_in_two_splits(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='s1')
        r.add(A_POSE, split='test', signer='s1')
        self.assertIn('FAIL 1 signer in more than one split', problems(r))

    def test_source_group_in_two_splits(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='s1', group='g', interval=(0, 3000))
        r.add(A_POSE, split='test', signer='s2', group='g', interval=(5000, 8000))
        self.assertIn('FAIL 1 sourceGroup in more than one split', problems(r))

    def test_same_clip_in_two_splits_under_distinct_aliases(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='s1')
        twin = r.add(A_POSE, split='test', signer='s2', recordingRef='renamed.hands.json', takeId='other')
        r.frames[-1] = r.frames[0]
        twin['digest'] = r.rows[0]['digest']
        self.assertIn('FAIL 1 row repeating the content of another row (a renamed copy)', problems(r))

    def test_same_clip_twice_in_one_split(self):
        r = Rows()
        r.add(A_POSE, signer='s1')
        r.add(A_POSE, signer='s1')
        r.frames[-1], r.rows[-1]['digest'] = r.frames[0], r.rows[0]['digest']
        self.assertIn('FAIL 1 row repeating the content of another row (a renamed copy)', problems(r))

    def test_keys_are_compared_without_case_or_outer_spaces(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='S1', group='G7', interval=(0, 3000))
        r.add(A_POSE, split='test', signer=' s1 ', group='g7 ', interval=(5000, 8000))
        self.assertEqual(problems(r), ['FAIL 1 signer in more than one split', 'FAIL 1 sourceGroup in more than one split'])

    def test_overlapping_extraction(self):
        r = Rows()
        r.add(A_POSE, group='g', interval=(0, 3000))
        r.add(A_POSE, group='g', interval=(500, 3500))
        r.add(A_POSE, group='g', interval=(3500, 6500))  # touching the one before is not an overlap
        self.assertEqual(problems(r), ['FAIL 1 row overlapping another extraction of its sourceGroup'])

    def test_missing_or_blank_signer(self):
        r = Rows()
        r.add(A_POSE, signerKey=' ')
        del r.add(A_POSE)['signerKey']
        self.assertIn('FAIL 2 rows with a missing or blank signerKey', problems(r))

    def test_digest_must_match_the_recording(self):
        r = Rows()
        r.add(A_POSE)['digest'] = ev.digest(B_POSE)
        self.assertIn('FAIL 1 row whose digest does not match its recording', problems(r))

    def test_digest_ignores_number_spelling_but_not_points(self):
        same = [{**f, 't': float(f['t'])} for f in A_POSE]
        self.assertEqual(ev.digest(same), ev.digest(A_POSE))
        self.assertNotEqual(ev.digest(B_POSE), ev.digest(A_POSE))

    def test_wrong_fields_are_refused(self):
        r = Rows()
        r.add(A_POSE, split='train')
        r.add(A_POSE, intent='maybe')
        r.add(A_POSE, performed='sign-b')  # a correct try must perform the asked sign
        r.add(B_POSE, performed='sign-a', intent='wrong')  # a wrong try must not
        r.add(A_POSE, interval=(3000, 1000))
        r.add(A_POSE, requested='sign-q2')
        r.add(A_POSE, interval=(0, 10 ** 400))  # too big for a float
        self.assertEqual(problems(r), ['FAIL 7 rows with a missing or wrong field'])


class Report(unittest.TestCase):
    def strong(self, r, sign, own_pose, wrong_pose, wrong_sign):
        r.many(own_pose, 30, 5, requested=sign)
        for performed in (wrong_sign, 'partial', 'idle'):  # NFR-11's mix; synthetic poses the entry refuses
            r.many(wrong_pose, 10, 5, requested=sign, performed=performed, intent='wrong')

    def test_one_failing_sign_amid_strong_totals(self):
        r = Rows()
        self.strong(r, 'sign-a', A_POSE, B_POSE, 'sign-b')
        self.strong(r, 'sign-b', B_POSE, A_POSE, 'sign-a')
        self.strong(r, 'sign-c', A_POSE, B_POSE, 'sign-b')  # asked C, signed in a pose the C entry refuses
        out = report(r)
        self.assertIn('sign-a correct accept 100% (30/30) signers 5 range 100-100% devices 100-100% cantSee 0 meets gate', out)
        self.assertIn('sign-a wrong reject 100% (30/30) signers 5 range 100-100% devices 100-100% cantSee 0 meets gate', out)
        self.assertIn('sign-c correct accept 0% (0/30) signers 5 range 0-0% devices 0-0% cantSee 0 below gate', out)
        self.assertIn('eligible: sign-a, sign-b\n', out)

    def test_all_cant_see_negative_set_is_not_a_reject(self):
        r = Rows()
        r.many(A_POSE, 30, 5)
        r.many(NO_HAND, 30, 5, performed='idle', intent='wrong')
        out = report(r)
        self.assertIn('sign-a wrong reject 0% (0/30) signers 5 range 0-0% devices 0-0% cantSee 30 below gate', out)
        self.assertIn('visibility failures: no-hand 30, partly-out 0, too-dark 0, too-far 0', out)
        self.assertIn('eligible: none', out)

    def test_insufficient_data(self):
        r = Rows()
        r.many(A_POSE, 29, 5)  # one try short
        r.many(B_POSE, 40, 4, performed='sign-b', intent='wrong')  # one signer short
        out = report(r)
        self.assertIn('sign-a correct accept 100% (29/29) signers 5 range 100-100% devices 100-100% cantSee 0 insufficient data', out)
        self.assertIn('sign-a wrong reject 100% (40/40) signers 4 range - devices - cantSee 0 insufficient data', out)
        self.assertIn('eligible: none', out)

    def test_a_missing_intent_is_insufficient(self):
        out = report(Rows().many(A_POSE, 30, 5))
        self.assertIn('sign-a wrong reject - (0/0) signers 0 insufficient data', out)
        self.assertIn('sign-b correct accept - (0/0) signers 0 insufficient data', out)  # a checker sign with no tries

    def test_incomplete_cell_keeps_a_sign_off(self):
        r = Rows()
        self.strong(r, 'sign-a', A_POSE, B_POSE, 'sign-b')
        r.add(A_POSE, signer='s6')  # a signer with correct tries only
        out = report(r)
        self.assertIn('sign-a correct accept 100% (31/31) signers 6', out)
        self.assertIn('sign-a: not eligible: incomplete cells 1 (a signer on a device with only correct or only wrong tries)', out)
        self.assertIn('eligible: none', out)

    def test_wrong_tries_need_the_nfr_11_mix(self):
        r = Rows()
        r.many(A_POSE, 30, 5)
        r.many(B_POSE, 30, 5, performed='partial', intent='wrong')
        out = report(r)
        self.assertIn('sign-a wrong reject 100% (30/30) signers 5 range 100-100% devices 100-100% cantSee 0 meets gate', out)
        self.assertIn('sign-a: not eligible: wrong tries lack look-alike, idle (NFR-11 mix)', out)
        self.assertIn('eligible: none', out)

    def test_only_a_listed_look_alike_counts_in_the_mix(self):
        r = Rows()
        r.many(B_POSE, 30, 5, requested='sign-b')
        for performed in ('sign-c', 'partial', 'idle'):  # sign-b's entry lists sign-a, not sign-c
            r.many(A_POSE, 10, 5, requested='sign-b', performed=performed, intent='wrong')
        self.assertIn('sign-b: not eligible: wrong tries lack look-alike (NFR-11 mix)', report(r))

    def test_a_device_one_signer_used_is_not_in_the_device_range(self):
        r = Rows()
        r.many(A_POSE, 30, 5)
        r.add(B_POSE, signer='s1', device='solo')  # the only try on its device: 0%, one person's rate
        self.assertIn('sign-a correct accept 96% (30/31) signers 5 range 85-100% devices 100-100%', report(r))

    def test_a_recording_changed_after_its_check_stops_the_judging(self):
        r = Rows()
        r.add(A_POSE)
        r.add(A_POSE)
        for changed in (B_POSE, None):  # other content, or gone
            with self.assertRaisesRegex(ValueError, '^a recording changed during the run$'):
                ev.answers_of(r.rows, [r.frames[0], changed], CHECKER, N)

    def test_rates_are_rounded_down(self):
        r = Rows()
        r.add(A_POSE)
        r.add(A_POSE)
        r.add(B_POSE)
        self.assertIn('sign-a correct accept 66% (2/3)', report(r))

    def test_confusion_table_and_split_counts(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='f1')
        r.many(B_POSE, 3, 2, performed='sign-b', intent='wrong')
        r.many(B_POSE, 2, 2, performed='partial', intent='wrong')
        out = report(r)
        self.assertIn('rows: fit 1, calibration 0, test 5; test signers 2', out)
        self.assertIn('confusion: asked sign-a, signed sign-b: 3 tries, 0 matched, 3 notMatched, 0 cantSee', out)
        self.assertIn('confusion: asked sign-a, signed partial: 2 tries, 0 matched, 2 notMatched, 0 cantSee', out)

    def test_ranges_spread_over_signers(self):
        r = Rows()
        for i in range(30):  # s1 to s4 always pass, s5 never
            r.add(B_POSE if i % 5 == 4 else A_POSE, signer='s%d' % (i % 5 + 1))
        self.assertIn('sign-a correct accept 80% (24/30) signers 5 range 0-100%', report(r))

    def test_no_checker_entry(self):
        out = report(Rows().many(A_POSE, 30, 5, requested='sign-d'))
        self.assertIn('sign-d: no checker entry; not eligible', out)

    def test_report_prints_no_id_digest_or_point(self):
        r = Rows()
        self.strong(r, 'sign-a', A_POSE, B_POSE, 'sign-b')
        out = report(r)
        private(self, out, r.rows)
        self.assertNotIn(str(A_POSE[0]['hands'][0]['points'][0][0]), out)


class CommandLine(unittest.TestCase):
    def run_main(self, r, checker=None):
        checker = checker or {'version': 1, 'signs': CHECKER}
        with tempfile.TemporaryDirectory() as top:
            d = Path(top) / 'manifest'  # a reference with ../ reaches a real file in top
            d.mkdir()
            for row, frames in zip(r.rows, r.frames):
                recording = {'version': 1, 'hands': 'study', 'sign': row.get('fileSign', row['requestedSign']), 'take': 1, 'fps': 30, 'frames': frames}
                (d / row['recordingRef']).write_text(json.dumps(recording).replace('"t": 7,', '"t": %d,' % 10 ** 400)
                                                     if row['takeId'] == 'huge' else json.dumps(recording), 'utf-8')
            (d / 'checker.json').write_text(json.dumps(checker), 'utf-8')
            (d / 'manifest.json').write_text(json.dumps(r.rows), 'utf-8')
            out = io.StringIO()
            with redirect_stdout(out):
                code = ev.main([str(d / 'manifest.json'), str(d / 'checker.json')])
            private(self, out.getvalue(), r.rows)
            return code, out.getvalue()

    def test_clean_run(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='f1')
        r.many(A_POSE, 30, 5)
        code, out = self.run_main(r)
        self.assertEqual(code, 0, out)
        self.assertIn('sign-a correct accept 100% (30/30)', out)

    def test_a_version_3_checker(self):  # SC-SMARTER-2a: made U hands of the shared cases, asked U and asked R
        file = json.loads((Path(__file__).resolve().parent.parent / 'shared/rules/signcheck/v3/net-synthetic.json').read_text('utf-8'))
        hold = {x['name']: x['input']['frames'] for x in file['examples']}['v3-hold-right-hand-matches']
        r = Rows()
        r.add(hold, split='fit', signer='f1')
        r.many(hold, 30, 5, requested='sign-u')
        r.many(hold, 30, 5, requested='sign-r', performed='sign-u', intent='wrong')
        code, out = self.run_main(r, file['checker'])
        self.assertEqual(code, 0, out)
        self.assertIn('sign-u correct accept 100% (30/30)', out)
        self.assertIn('sign-r wrong reject 100% (30/30)', out)
        self.assertIn('sign-r: not eligible: wrong tries lack partial, idle', out)  # U counts as R's look-alike

    def test_leaked_split_stops_the_run(self):
        r = Rows()
        r.add(A_POSE, split='fit', signer='s1')
        r.many(A_POSE, 30, 5)
        code, out = self.run_main(r)
        self.assertEqual(code, 1)
        self.assertIn('FAIL 1 signer in more than one split', out)
        self.assertNotIn('accept', out)

    def test_a_reference_outside_the_manifest_folder_is_refused(self):
        r = Rows()
        r.add(A_POSE, recordingRef='../outside.hands.json')
        code, out = self.run_main(r)
        self.assertEqual(code, 1)
        self.assertIn('FAIL 1 row whose recording cannot be read or names another sign', out)

    def test_a_recording_of_another_sign_is_refused(self):
        r = Rows()
        r.add(A_POSE, fileSign='sign-b')  # the manifest says sign-a, the file sign-b
        r.add(B_POSE, performed='sign-b', intent='wrong', fileSign='sign-b')  # a B take used as a wrong try for A: fine
        code, out = self.run_main(r)
        self.assertEqual((code, out.strip()), (1, 'FAIL 1 row whose recording cannot be read or names another sign'))

    def test_a_number_too_big_for_a_float_is_a_fail_line(self):
        r = Rows()
        for _ in range(7):
            r.add(A_POSE)
        r.rows[6]['takeId'] = 'huge'  # its first time, 7, is written with 400 digits
        code, out = self.run_main(r)
        self.assertEqual((code, out.strip()), (1, 'FAIL 1 row whose recording cannot be read or names another sign'))

    def test_a_wrong_checker_is_a_fail_line(self):
        r = Rows()
        r.add(A_POSE)
        for checker in ({'version': 1}, {'version': 1, 'signs': []}, {'version': 1, 'signs': {'sign-a': 1}}):
            code, out = self.run_main(r, checker)
            self.assertEqual((code, out.strip()), (1, 'FAIL the manifest is not a list of rows, or the checker is not a checker.json'))
        lacking = {'version': 1, 'signs': {'sign-a': CHECKER['sign-a']}}  # its look-alike sign-b is not in the file
        code, out = self.run_main(r, lacking)
        self.assertEqual((code, out.strip()), (1, 'FAIL no entry for look-alike sign-b'))

    def test_integrity_runs_before_any_judging(self):
        r = Rows()
        r.add(A_POSE, split='fit')
        r.add(A_POSE)  # same signer s1 in fit and test; the checker would also make the judge stop
        code, out = self.run_main(r, {'version': 1, 'signs': {'sign-a': CHECKER['sign-a']}})
        self.assertEqual((code, out.strip()), (1, 'FAIL 1 signer in more than one split'))


if __name__ == '__main__':
    unittest.main()
