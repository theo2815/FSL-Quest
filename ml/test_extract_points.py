"""Checks of ml/extract_points.py on synthetic input (RG-3a; F-444; FR-21, FR-42, SR-17, NFR-10, NFR-11).

Usage: python -B ml/test_extract_points.py   (standard library only: the hand finder is a stand-in, no image is read)
"""
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import extract_points as ex  # noqa: E402
from build_checker import load_takes  # noqa: E402
from evaluate_field import integrity, read_frames  # noqa: E402

HAND = [{'side': 'right', 'points': [[0.5 + i / 100, 0.5, 0.0] for i in range(21)]}]


def still(path):
    """The stand-in hand finder: a hand unless the file name says nohand; the path moves the points."""
    name = Path(path).name
    if 'nohand' in name:
        return {'t': 0, 'light': 0.5, 'aspect': 1.0, 'hands': []}
    k = sum(map(ord, str(path))) / 10000
    return {'t': 0, 'light': 0.5, 'aspect': 1.0, 'hands': [{'side': 'right', 'points': [[x + k, y, z] for x, y, z in HAND[0]['points']]}]}


class Kaggle(unittest.TestCase):
    def test_an_augmented_copy_gets_its_originals_source_group(self):
        self.assertEqual(ex.source_group('Collated/A/100_jpg.rf.4a2c7f39.jpg'), 'A/100')
        self.assertEqual(ex.source_group('Collated/A/100.jpg'), 'A/100')
        self.assertNotEqual(ex.source_group('Collated/B/100.jpg'), 'A/100')

    def test_an_image_with_no_hand_is_skipped_and_counted(self):
        files = ['Collated/A/1.nohand.jpg', 'Collated/A/1.nohand_jpg.rf.aa.jpg', 'Collated/A/2.jpg', 'Collated/A/2_jpg.rf.bb.jpg']
        takes, counts = ex.kaggle_takes(files, still)
        self.assertEqual([(s, g) for s, g, _ in takes], [('sign-a', 'A/2')])  # one take per original, the copy unused
        self.assertEqual(counts[('sign-a', 'no-hand')], 2)
        self.assertEqual(counts[('sign-a', 'copy-unused')], 1)

    def test_a_copy_stands_in_when_its_original_has_no_hand(self):
        takes, counts = ex.kaggle_takes(['Collated/A/3_jpg.rf.cc.jpg', 'Collated/A/3.jpg'],
                                        lambda p: still('nohand' if p.endswith('/3.jpg') else p))
        self.assertEqual([g for _, g, _ in takes], ['A/3'])
        self.assertEqual(counts[('sign-a', 'no-hand')], 1)

    def test_a_j_or_z_still_never_becomes_a_motion_take(self):
        seen = []
        takes, counts = ex.kaggle_takes(['Collated/J/1.jpg', 'Collated/Z/1.jpg'], lambda p: seen.append(p) or still(p))
        self.assertEqual((takes, seen), ([], []))
        self.assertEqual((counts[('sign-j', 'still-of-a-moving-sign')], counts[('sign-z', 'still-of-a-moving-sign')]), (1, 1))

    def test_a_member_outside_a_letter_folder_is_counted_not_used(self):
        takes, counts = ex.kaggle_takes(['Collated/readme.jpg', 'Other/AB/1.jpg'], still)
        self.assertEqual((takes, counts[(None, 'unlabelled')]), ([], 2))

    def test_the_same_points_twice_are_one_take(self):
        takes, counts = ex.kaggle_takes(['Collated/A/7.jpg', 'Collated/A/8.jpg'], lambda p: still('same.jpg'))
        self.assertEqual((len(takes), counts[('sign-a', 'same-points')]), (1, 1))


class Zip(unittest.TestCase):
    def make(self, folder, names):
        path = Path(folder) / 'a.zip'
        with zipfile.ZipFile(path, 'w') as z:
            for n in names:
                z.writestr(n, b'x')
        return path

    def test_a_member_leaving_the_extract_folder_is_refused_and_nothing_is_written(self):
        for bad in ('../out.jpg', 'Collated/../../out.jpg', '/abs.jpg', 'C:/out.jpg', 'C:out.jpg', 'Collated\\..\\..\\out.jpg'):
            with tempfile.TemporaryDirectory() as d, self.subTest(bad=bad):
                dest = Path(d) / 'new'
                with self.assertRaises(ValueError):
                    ex.extract_zip(self.make(d, ['Collated/A/1.jpg', bad]), dest)
                self.assertFalse(dest.exists() and any(dest.iterdir()))
                self.assertEqual(sorted(p.name for p in Path(d).iterdir()), ['a.zip'] + (['new'] if dest.exists() else []))

    def test_a_folder_that_is_not_new_and_empty_is_refused(self):
        with tempfile.TemporaryDirectory() as d:
            dest = Path(d) / 'used'
            dest.mkdir()
            (dest / 'old').write_text('x')
            with self.assertRaises(ValueError):
                ex.extract_zip(self.make(d, ['Collated/A/1.jpg']), dest)

    def test_a_good_zip_is_extracted_and_listed(self):
        with tempfile.TemporaryDirectory() as d:
            dest = Path(d) / 'new'
            names = ex.extract_zip(self.make(d, ['Collated/A/1.jpg', 'Collated/B/2.jpg']), dest)
            self.assertEqual(names, ['Collated/A/1.jpg', 'Collated/B/2.jpg'])
            self.assertTrue((dest / 'Collated/B/2.jpg').is_file())


class Video(unittest.TestCase):
    FRAMES = [{'t': t, 'light': 0.5, 'aspect': 1.5, 'hands': HAND if 1000 <= t < 3000 or t >= 5000 else []}
              for t in range(0, 7000, 100)]

    def test_a_span_is_one_take_of_its_frames_and_a_span_with_no_hand_is_skipped(self):
        spans = {'sign-a': [[1000, 3000]], 'sign-j': [[5000, 6000]], 'sign-b': [[3000, 4900]]}
        takes, counts = ex.video_takes(self.FRAMES, spans)
        got = {(s, iv[0], iv[1], len(f)) for s, iv, f in takes}
        self.assertEqual(got, {('sign-a', 1000, 3000, 20), ('sign-j', 5000, 6000, 10)})
        self.assertEqual(counts[('sign-b', 'no-hand-take')], 1)
        self.assertEqual(counts[('sign-a', 'no-hand-frame')], 0)

    def test_spans_that_overlap_or_name_no_letter_are_refused(self):
        for spans in ({'sign-a': [[0, 2000]], 'sign-b': [[1500, 3000]]}, {'sign-?': [[0, 10]]}, {'sign-a': [[20, 10]]}):
            with self.subTest(spans=spans), self.assertRaises(ValueError):
                ex.video_takes(self.FRAMES, spans)


class Output(unittest.TestCase):
    def test_written_takes_are_recordings_and_their_manifest_passes_the_rg1_integrity_check(self):
        kaggle, _ = ex.kaggle_takes(['Collated/A/1.jpg', 'Collated/A/1_jpg.rf.x.jpg', 'Collated/A/2.jpg', 'Collated/E/1.jpg'], still)
        drive, _ = ex.video_takes(Video.FRAMES, {'sign-a': [[1000, 3000]], 'sign-j': [[5000, 6000]]})
        with tempfile.TemporaryDirectory() as d:
            out = Path(d).resolve()  # as evaluate_field.main gives read_frames
            rows = ex.write_kaggle(kaggle, out) + ex.write_drive(drive, 60.0, out)
            self.assertEqual({r['split'] for r in rows if r['signerKey'] == 'os2c-kaggle'}, {'fit'})
            self.assertEqual({r['split'] for r in rows if r['signerKey'] == 'os2c-drive'}, {'calibration'})
            self.assertEqual([r['requestedSign'] for r in rows if r.get('formCheck')], ['sign-e'])
            self.assertTrue((out / 'kaggle-formcheck/sign-e.1.os2c-kaggle.hands.json').is_file())
            self.assertEqual(integrity(rows, [ex.digest(read_frames(out, r)) for r in rows]), [])
            takes, claims = load_takes(out)  # build_checker reads them: the names and shape are a recording's
            self.assertEqual((sorted(takes), claims), (['sign-a', 'sign-e', 'sign-j'], {'os2c-kaggle', 'os2c-drive'}))
            j = json.loads((out / 'drive/sign-j.1.os2c-drive.hands.json').read_text('utf-8'))
            self.assertEqual((j['fps'], len(j['frames'])), (60, 10))
            self.assertEqual(json.loads((out / 'kaggle/sign-a.1.os2c-kaggle.hands.json').read_text('utf-8'))['fps'], 0)


if __name__ == '__main__':
    unittest.main()
