"""NFR-53: every MVP requirement of a finished phase is proved by a test, a named person, or a note (S2-31c).
Usage: python -X utf8 tools/reqtrace.py --list tools/mvp-requirements.json --names <file> --part web|android

The list holds one row per MVP requirement ID: its roadmap phase and, per app, `test`, `person`, `owed` or `na`.
The names file holds one test name per line. For each ID of a finished phase it fails when the part's column is
`test` and no name holds the ID as a whole word, `person` with an empty `by`, or `owed` or `na` with an empty `note`.
It also fails on an ID listed twice. Prints FAIL and INFO lines, then RESULT PASS or RESULT FAIL.
The list's drift from the vault requirement files is checked by hand (the vault is not in this repository).
"""
import argparse, json, re, sys
from collections import Counter
from pathlib import Path

KINDS = ('test', 'person', 'owed', 'na')


def problems(data, names, part):
    finished, bad, info = set(data['finished']), [], []
    seen = Counter(r['id'] for r in data['requirements'])
    bad += ['FAIL %s: twice in the list' % i for i, n in seen.items() if n > 1]
    for r in data['requirements']:
        kind = r[part]
        if kind not in KINDS:
            bad.append('FAIL %s: %s is "%s", not one of %s' % (r['id'], part, kind, ', '.join(KINDS)))
            continue
        if r['phase'] not in finished:
            continue
        # shortcut: contains, not starts-with; tighten when every test name starts with its ID
        if kind == 'test' and not any(re.search(r'\b%s\b' % re.escape(r['id']), n) for n in names):
            bad.append('FAIL %s: no %s test names %s' % (r['id'], part, r['id']))
        elif kind == 'person' and not r['by'].strip():
            bad.append('FAIL %s: person check names nobody' % r['id'])
        elif kind in ('owed', 'na') and not r['note'].strip():
            bad.append('FAIL %s: %s with no note' % (r['id'], kind))
        elif kind == 'owed':
            info.append('INFO %s: owed: %s' % (r['id'], r['note']))
    done = Counter(r[part] for r in data['requirements'] if r['phase'] in finished)
    info.append('INFO %s: %s' % (part, ', '.join('%d %s' % (done[k], k) for k in KINDS)))
    return bad, info


def main():
    a = argparse.ArgumentParser()
    a.add_argument('--list', required=True)
    a.add_argument('--names', required=True)
    a.add_argument('--part', required=True, choices=('web', 'android'))
    args = a.parse_args()
    data = json.loads(Path(args.list).read_text('utf-8'))
    names = [l for l in Path(args.names).read_text('utf-8').splitlines() if l.strip()]
    bad, info = problems(data, names, args.part)
    print('\n'.join(info + bad))
    print('RESULT ' + ('FAIL' if bad else 'PASS'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
