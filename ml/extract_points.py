"""Extract numeric hand points from the two OS-2c sources into recordings and RG-1 manifest rows (RG-3a; F-444; FR-21,
FR-42, SR-17, NFR-10, NFR-11).

Usage, from the code folder, with the Python environment of ml/requirements.txt (kept outside the code folder):
  python -I ml/extract_points.py kaggle <archive.zip> <new extract folder> <out folder>
  python -I ml/extract_points.py video <video.mp4> <spans.json> <out folder>
The out folder is ml/data/os2c (ignored). spans.json maps a sign to its performances in the video, [[startMs, endMs], ...].

Kaggle (os2c-kaggle, owner 2026-12-11): every member path is checked before anything is written. A letter folder's
image and its Roboflow copies (<stem>_jpg.rf.<hash>.jpg) are one sourceGroup and give one take: the original when it has
a hand, else the first copy that has one. Its other copies are not used, since they repeat one performance. A J or Z
still is never a take (a moving sign is judged by its path, F-444). E, G and T go to formcheck/kaggle/ with formCheck
set: they stay out of a shipped checker until the FSL form check (OS-2b) passes. Every other take goes to
checker/<source>/, the folder to give ml/build_checker.py. A take with no frame judge.py calls usable is not written
(a builder refuses such a take), and a source's folders must be empty: a rerun goes into a new out folder.
Drive video (os2c-drive): read in place, nothing of it is copied; one take per span, at the video's own aspect.
Each source is one signerKey (its people are unknown) and one split: the Kaggle set fit, the video calibration, so the
RG-1 integrity check (a signer in one split only) holds. A take is one frame or one span of frames in the recorder's
shape ({t, light, aspect, hands}, light the mean brightness of a 16 by 16 copy as tracker.worker.ts), written as
<sign>.<take>.<claim>.hands.json. The hand finder is shared/models/hand_landmarker.task with one hand, as the website.
Only counts are printed: no point, digest or file name. Then run the RG-1 integrity check:
  python -X utf8 ml/evaluate_field.py <out folder>/manifest.json <checker.json>
"""
import json
import os
import re
import sys
import zipfile
from collections import Counter, defaultdict
from pathlib import Path, PurePosixPath

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
from build_checker import LETTERS, MOVE_SIGNS, is_num, usable_frames  # noqa: E402
from evaluate_field import digest  # noqa: E402
from judge import load_numbers  # noqa: E402

MODEL = ROOT / 'shared/models/hand_landmarker.task'
JPEG = ('.jpg', '.jpeg')  # the set is jpgs only; any other member is never written, so no .py of it reaches git
JPEG_START, MAX_IMAGE_BYTES = b'\xff\xd8\xff', 20_000_000  # only jpeg data reaches a decoder; a set image is under 1 MB
FORM_CHECK = ('sign-e', 'sign-g', 'sign-t')  # the forms the OS-2b reviewer sheet checks before a shipped checker
MAX_MEMBERS, MAX_UNZIPPED = 50_000, 2_000_000_000  # the set is 11,700 images, about 0.14 GB
os.environ['OPENCV_IO_MAX_IMAGE_PIXELS'] = str(40_000_000)  # set before cv2 loads: a jpg claiming more is unreadable
SOURCES = {'kaggle': ('os2c-kaggle', 'fit', 'kaggle-stills'), 'drive': ('os2c-drive', 'calibration', 'drive-video')}


def source_group(member):
    """'Collated/A/100_jpg.rf.<hash>.jpg' and 'Collated/A/100.jpg' are both 'A/100'."""
    p = PurePosixPath(member)
    stem = re.sub(r'_[a-z]+\.rf\..*$', '', p.name) if '.rf.' in p.name else p.stem
    return '%s/%s' % (p.parent.name, re.sub(r'[^\w]+', '-', stem))  # Roboflow's renaming: '1 (2)' is '1-2-'


def private(folder):
    """ValueError unless folder is under ml/data/ (ignored) or outside the code folder, so nothing written enters git."""
    f = Path(folder).resolve()
    if f.is_relative_to(ROOT) and not f.is_relative_to(ROOT / 'ml/data'):
        raise ValueError('a folder inside the code folder but outside ml/data/')


def starts(z, info):
    with z.open(info) as f:
        return f.read(3)


def extract_zip(archive, dest):
    """Extract into dest, a new or empty folder, after checking every member; ValueError and nothing written otherwise."""
    dest = Path(dest)
    private(dest)
    if dest.exists() and any(dest.iterdir()):
        raise ValueError('the extract folder is not new and empty')
    with zipfile.ZipFile(archive) as z:
        infos = z.infolist()
        if len(infos) > MAX_MEMBERS or sum(i.file_size for i in infos) > MAX_UNZIPPED:
            raise ValueError('the zip holds more than expected')
        root = dest.resolve()
        bad = sum(':' in i.filename or i.filename.startswith(('/', '\\')) or '..' in re.split(r'[/\\]', i.filename)
                  or not (root / i.filename).resolve().is_relative_to(root) for i in infos)
        if bad:
            raise ValueError('%d zip member(s) would leave the extract folder' % bad)
        dest.mkdir(parents=True, exist_ok=True)
        jpegs = sorted(i.filename for i in infos if i.filename.lower().endswith(JPEG) and starts(z, i) == JPEG_START)
        z.extractall(dest, jpegs)
        return jpegs


def kaggle_takes(members, detect):
    """One (sign, sourceGroup, frame) per sourceGroup with a hand, and Counter{(sign, reason)}; detect(member) -> frame,
    or None for an image that cannot be read."""
    groups, counts = defaultdict(list), Counter()
    for m in members:
        letter = PurePosixPath(m).parent.name
        sign = 'sign-' + letter.lower()
        if not m.lower().endswith(JPEG):
            counts[(None, 'not-a-jpeg')] += 1
        elif len(letter) != 1 or sign not in LETTERS:
            counts[(None, 'unlabelled')] += 1
        elif sign in MOVE_SIGNS:
            counts[(sign, 'still-of-a-moving-sign')] += 1
        else:
            groups[(sign, source_group(m))].append(m)
    takes, seen, n = [], set(), load_numbers()
    for (sign, group), ms in sorted(groups.items()):
        ms.sort(key=lambda m: ('.rf.' in m, m))  # the original first
        for i, m in enumerate(ms):
            frame = detect(m)
            if frame is None:
                counts[(sign, 'unreadable')] += 1
                continue
            if not frame['hands']:
                counts[(sign, 'no-hand')] += 1
                continue
            if not usable_frames([frame], n):  # a builder refuses it; a later copy may still do
                counts[(sign, 'no-usable-frame')] += 1
                continue
            d = digest([frame])
            if d in seen:
                counts[(sign, 'same-points')] += 1
            else:
                seen.add(d)
                takes.append((sign, group, frame))
            counts[(sign, 'copy-unused')] += len(ms) - i - 1
            break
    return takes, counts


def check_spans(spans):
    """The spans as sorted (start, end, sign); ValueError for no span, a span naming no letter, empty or overlapping."""
    try:
        flat = sorted((s, e, sign) for sign, ss in spans.items() for s, e in ss)
        good = flat and all(sign in LETTERS and is_num(s) and is_num(e) and 0 <= s < e for s, e, sign in flat)
    except (AttributeError, TypeError, ValueError):
        good = False
    if not good or any(b[0] < a[1] for a, b in zip(flat, flat[1:])):
        raise ValueError('no span, or a span names no letter, is empty or overlaps another')
    return flat


def video_takes(frames, spans):
    """One (sign, [start, end], frames) per span with a hand in some frame, and Counter{(sign, reason)}."""
    takes, counts = [], Counter()
    for s, e, sign in check_spans(spans):
        mine = [f for f in frames if s <= f['t'] < e]
        counts[(sign, 'no-hand-frame')] += sum(not f['hands'] for f in mine)
        if any(f['hands'] for f in mine):
            takes.append((sign, [s, e], mine))
        else:
            counts[(sign, 'no-hand-take')] += 1
    return takes, counts


def folders_of(source):
    return ['checker/' + source] + (['formcheck/' + source] if source == 'kaggle' else [])


def fresh(out, source):
    """ValueError when a folder of this source already holds a file: old takes would stay beside the new."""
    if any((out / f).is_dir() and any((out / f).iterdir()) for f in folders_of(source)):
        raise ValueError('the out folder already holds %s takes: use a new out folder' % source)


def write_takes(takes, source, out, counts, fps=0):
    """Write each (sign, sourceGroup or interval, frames) with a usable frame as a recording, counting the others in
    counts; return the manifest rows. ValueError when a folder of this source already holds a file."""
    claim, split, device = SOURCES[source]
    folders = folders_of(source)
    fresh(out, source)
    n = load_numbers()
    rows, numbers = [], Counter()
    for sign, where, frames in takes:
        if not usable_frames(frames, n):
            counts[(sign, 'no-usable-frame')] += 1
            continue
        numbers[sign] += 1
        folder = folders[1] if source == 'kaggle' and sign in FORM_CHECK else folders[0]
        ref = '%s/%s.%d.%s.hands.json' % (folder, sign, numbers[sign], claim)
        (out / folder).mkdir(parents=True, exist_ok=True)
        rec = {'version': 1, 'hands': claim, 'sign': sign, 'take': numbers[sign], 'fps': fps, 'frames': frames}
        (out / ref).write_text(json.dumps(rec, separators=(',', ':')), 'utf-8')
        row = {'signerKey': claim, 'sourceGroup': where if source == 'kaggle' else 'drive-video', 'takeId': ref,
               'intervalMs': [0, 1] if source == 'kaggle' else where, 'digest': digest(frames), 'split': split,
               'device': device, 'requestedSign': sign, 'performedSign': sign, 'intent': 'correct', 'recordingRef': ref}
        if folder.startswith('formcheck/'):
            row['formCheck'] = 'OS-2b'
        rows.append(row)
    return rows


def write_kaggle(takes, out, counts):
    return write_takes([(s, g, [f]) for s, g, f in takes], 'kaggle', Path(out), counts)


def write_drive(takes, video_fps, out, counts):
    return write_takes(takes, 'drive', Path(out), counts, round(video_fps))


def light_of(rgb):
    import cv2
    small = cv2.resize(rgb, (16, 16), interpolation=cv2.INTER_AREA).reshape(-1, 3) / 255
    return float((small @ [0.299, 0.587, 0.114]).mean())


def frame_of(rgb, result, t):
    hands = [{'side': h[0].category_name.lower(), 'points': [[round(p.x, 6), round(p.y, 6), round(p.z, 6)] for p in pts]}
             for pts, h in zip(result.hand_landmarks, result.handedness)]
    return {'t': t, 'light': round(light_of(rgb), 6), 'aspect': rgb.shape[1] / rgb.shape[0], 'hands': hands}


def landmarker(video):
    from mediapipe.tasks.python import BaseOptions, vision
    mode = vision.RunningMode.VIDEO if video else vision.RunningMode.IMAGE
    return vision.HandLandmarker.create_from_options(vision.HandLandmarkerOptions(
        base_options=BaseOptions(model_asset_path=str(MODEL)), running_mode=mode, num_hands=1))


def read_rgb(path):
    """The image as RGB, or None: not jpeg data, too big, or not readable (an error's text would hold the path)."""
    try:
        data = Path(path).read_bytes() if Path(path).stat().st_size <= MAX_IMAGE_BYTES else b''
    except OSError:
        return None
    if not data.startswith(JPEG_START):  # cv2 picks its decoder from the bytes, so a png named .jpg stops here
        return None
    import cv2
    import numpy as np
    try:  # imread cannot open every Windows path
        bgr = cv2.imdecode(np.frombuffer(data, np.uint8), cv2.IMREAD_COLOR)
    except (cv2.error, MemoryError):
        return None
    return None if bgr is None else cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)


def run_kaggle(archive, dest, out):
    import mediapipe as mp
    members = extract_zip(archive, dest)
    with landmarker(False) as finder:
        def detect(m):
            rgb = read_rgb(Path(dest) / m)
            return None if rgb is None else frame_of(rgb, finder.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=rgb)), 0)
        takes, counts = kaggle_takes(members, detect)
    return write_kaggle(takes, out, counts), counts


def run_video(video, spans_path, out):
    import cv2
    import mediapipe as mp
    spans = json.loads(Path(spans_path).read_text('utf-8'))
    end = check_spans(spans)[-1][1]  # checked before the long pass
    cap = cv2.VideoCapture(str(video))
    cap.set(cv2.CAP_PROP_ORIENTATION_AUTO, 1)  # upright, as a player shows it: the Drive video is stored turned 270
    fps, frames = cap.get(cv2.CAP_PROP_FPS), []
    if not fps > 0:
        raise ValueError('the video cannot be read')
    with landmarker(True) as finder:
        while True:
            ok, bgr = cap.read()
            t = round(cap.get(cv2.CAP_PROP_POS_MSEC), 3)  # the frame's own time, right for a variable frame rate too
            if not ok or t >= end:
                break
            if frames and int(t) <= int(frames[-1]['t']):  # the hand finder needs rising times; a repeated time is skipped
                continue
            rgb = cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)
            frames.append(frame_of(rgb, finder.detect_for_video(mp.Image(image_format=mp.ImageFormat.SRGB, data=rgb), int(t)), t))
    cap.release()
    takes, counts = video_takes(frames, spans)
    return write_drive(takes, fps, out, counts), counts


def inventory(rows, counts):
    """Counts per source, letter and split, the reasons a picture or frame gave no take, and the letters with none."""
    lines = []
    per = Counter((r['signerKey'], r['requestedSign'], r['split'], 'formCheck' in r) for r in rows)
    for (src, sign, split, flag), c in sorted(per.items()):
        lines.append('%s %s %s takes %d%s' % (src, sign, split, c, ' (formCheck OS-2b)' if flag else ''))
    for (src, sign, why), c in sorted(counts.items(), key=str):
        if c:
            lines.append('%s %s %s %d' % (src, sign or '-', why, c))
    for src in sorted({r['signerKey'] for r in rows} | {k[0] for k in counts}):
        have = {r['requestedSign'] for r in rows if r['signerKey'] == src}
        lines.append('%s gaps: %s' % (src, ', '.join(s for s in LETTERS if s not in have) or 'none'))
    return lines


def main(argv):
    if len(argv) != 4 or argv[0] not in ('kaggle', 'video'):
        print(__doc__.split('\n\n')[1])
        return 2
    source = 'kaggle' if argv[0] == 'kaggle' else 'drive'
    out = Path(argv[3])
    private(out)
    fresh(out, source)  # before the long pass
    rows, counts = run_kaggle(argv[1], argv[2], out) if source == 'kaggle' else run_video(argv[1], argv[2], out)
    claim = SOURCES[source][0]
    (out / ('%s.rows.json' % source)).write_text(json.dumps(rows, indent=1), 'utf-8')
    (out / ('%s.counts.json' % source)).write_text(json.dumps([[claim, *k, c] for k, c in counts.items()]), 'utf-8')
    all_rows, all_counts = [], Counter()
    for s in SOURCES:
        if (out / ('%s.rows.json' % s)).is_file():
            all_rows += json.loads((out / ('%s.rows.json' % s)).read_text('utf-8'))
            all_counts.update({(c, sign, why): n for c, sign, why, n in json.loads((out / ('%s.counts.json' % s)).read_text('utf-8'))})
    (out / 'manifest.json').write_text(json.dumps(all_rows, indent=1), 'utf-8')
    (out / 'inventory.txt').write_text('\n'.join(inventory(all_rows, all_counts)) + '\n', 'utf-8')
    print('%s: %d takes written; manifest rows %d; inventory.txt rewritten' % (claim, len(rows), len(all_rows)))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
