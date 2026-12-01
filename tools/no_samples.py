"""A release build holds no sample state and no gallery (UB-05). Usage: python -X utf8 tools/no_samples.py web/build

Every sample file holds the string FSLQ-SAMPLE in its data and the gallery holds FSLQ-GALLERY in its markup, so either
one survives into any built file that took them in. Fails on a file that holds one, or when the folder is missing or
empty (a check of nothing is no check). The Android release file is added by UB-10.
Prints FAIL lines, then RESULT PASS or RESULT FAIL.
"""
import sys
from pathlib import Path

MARKS = [b'FSLQ-SAMPLE', b'FSLQ-GALLERY']


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    build = Path(sys.argv[1])
    files = [f for f in build.rglob('*') if f.is_file()] if build.is_dir() else []
    bad = [] if files else ['FAIL %s: no build to check; build it first' % build]
    for f in files:
        data = f.read_bytes()
        bad += ['FAIL %s holds %s' % (f.relative_to(build).as_posix(), m.decode()) for m in MARKS if m in data]
    print('\n'.join(bad + ['INFO %d files checked' % len(files)]))
    print('RESULT ' + ('FAIL' if bad else 'PASS'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
