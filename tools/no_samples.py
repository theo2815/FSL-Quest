"""A release build holds no sample state and no gallery (UB-05, the Android file UB-10).
Usage: python -X utf8 tools/no_samples.py web/build | android/app/build/outputs/apk/release/app-release-unsigned.apk

Every sample file holds the string FSLQ-SAMPLE in its data and the gallery holds FSLQ-GALLERY, so either one survives
into any built file that took them in. An Android release file (.apk) is a zip whose code is compressed, so each file
inside it is read unpacked. Fails on a file that holds one, or when the build is missing or empty (a check of nothing
is no check).
Prints FAIL lines, then RESULT PASS or RESULT FAIL.
"""
import sys, zipfile
from pathlib import Path

MARKS = [b'FSLQ-SAMPLE', b'FSLQ-GALLERY']


def built_files(build):
    """(name, bytes) of every file of a build folder or of an .apk."""
    if build.suffix == '.apk' and build.is_file():
        with zipfile.ZipFile(build) as z:
            return [(i.filename, z.read(i)) for i in z.infolist() if not i.is_dir()]
    files = [f for f in build.rglob('*') if f.is_file()] if build.is_dir() else []
    return [(f.relative_to(build).as_posix(), f.read_bytes()) for f in files]


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    build = Path(sys.argv[1])
    files = built_files(build)
    bad = [] if files else ['FAIL %s: no build to check; build it first' % build]
    for name, data in files:
        bad += ['FAIL %s holds %s' % (name, m.decode()) for m in MARKS if m in data]
    print('\n'.join(bad + ['INFO %d files checked' % len(files)]))
    print('RESULT ' + ('FAIL' if bad else 'PASS'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
