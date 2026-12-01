"""Only allowed libraries (UB-04). Usage: python -X utf8 tools/deps.py web/package.json tools/deps-allowed.json

Fails on a library in package.json (any dependency list) that is not in the "web" list of deps-allowed.json.
Prints a FAIL line per library, then RESULT PASS or RESULT FAIL.
"""
import json, sys
from pathlib import Path

SECTIONS = ('dependencies', 'devDependencies', 'optionalDependencies', 'peerDependencies')


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    pkg = json.loads(Path(sys.argv[1]).read_text('utf-8'))
    allowed = set(json.loads(Path(sys.argv[2]).read_text('utf-8'))['web'])
    names = sorted({n for s in SECTIONS for n in pkg.get(s, {})})
    fails = ['FAIL %s is listed in %s but is not in %s' % (n, sys.argv[1], sys.argv[2]) for n in names if n not in allowed]
    print('\n'.join(fails) if fails else 'PASS %d libraries, all allowed' % len(names))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
