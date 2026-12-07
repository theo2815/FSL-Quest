"""Self-test of tools/reqtrace.py, the NFR-53 trace from each MVP requirement to the tests that prove it (S2-31c).
Usage: python -X utf8 tools/selftest/reqtrace.py

Runs reqtrace.py on temporary lists and names files, one planted case each. Prints PASS or FAIL per case, then
RESULT PASS or RESULT FAIL.
"""
import json, re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def row(id, phase='A3', web='test', by='', note='', server=None):
    r = {'id': id, 'phase': phase, 'web': web, 'android': 'test', 'by': by, 'note': note}
    if server is not None:
        r['server'] = server
    return r


GOOD = [row('FR-28'), row('FR-21', web='person', by='FSL reviewer'), row('FR-132', web='owed', note='no video in S2'),
        row('NFR-36', web='na', note='Android only')]
NAMES = ['flows: FR-28 the quiz gate opens the next step', 'unrelated test']

# (name, rows, names, a line that must be printed, or None when the run must pass, *extra)
CASES = [
    ('a: every finished-phase test ID has a name', GOOD, NAMES, None),
    ('b: a finished-phase ID with no test', GOOD, ['unrelated test'], r'^FAIL FR-28: no web test names FR-28$'),
    ('c: the same gap in an unfinished phase', [row('FR-28', phase='A4')], ['unrelated test'], None),
    ('d: person with no one named', [row('FR-21', web='person')], NAMES, r'^FAIL FR-21: person check names nobody$'),
    ('e: owed with no note', [row('FR-132', web='owed')], NAMES, r'^FAIL FR-132: owed with no note$'),
    ('f: an ID twice in the list', GOOD + [row('FR-28')], NAMES, r'^FAIL FR-28: twice in the list$'),
    ('g: FR-13 does not count for a test of FR-132', [row('FR-13')], ['FR-132 half speed'], r'^FAIL FR-13: no web test names FR-13$'),
    ('h: a server row set to test with no server test naming it', [row('NFR-14', server='test')], ['unrelated test'],
     r'^FAIL NFR-14: no server test names NFR-14$', 'server'),
    ('i: a row with no server column is skipped under --part server', [row('FR-28')], NAMES, None, 'server'),
    ('j: a server na with no note', [row('SR-15', server='na')], NAMES, r'^FAIL SR-15: na with no note$', 'server'),
    ('k: a server row set to test with a server test named for it', [row('NFR-14', server='test')],
     ['NFR-14: a user reads only their own rows'], None, 'server'),
    ('l: a pgTAP description that starts with the ID counts', [row('NFR-14', server='test')], [], None,
     'server', "select ok(true, 'NFR-14: a user reads only their own rows');"),
    ('m: an ID in a comment of a test file does not count', [row('NFR-14', server='test')], [],
     r'^FAIL NFR-14: no server test names NFR-14$',
     'server', "-- NFR-14 is proved here, in a comment\nselect ok(true, 'something else');"),
]


def run(rows, names, part='web', sql=None):
    with tempfile.TemporaryDirectory() as d:
        listf = Path(d) / 'list.json'
        listf.write_text(json.dumps({'version': 1, 'finished': ['A1', 'A2', 'A3', 'A5', 'A6', 'A7', 'A8'], 'requirements': rows}), 'utf-8')
        if sql is not None:
            (Path(d) / 't.test.sql').write_text(sql, 'utf-8')
            src = ['--sql', d]
        else:
            namesf = Path(d) / 'names.txt'
            namesf.write_text('\n'.join(names) + '\n', 'utf-8')
            src = ['--names', namesf]
        p = subprocess.run([sys.executable, '-X', 'utf8', str(ROOT / 'tools/reqtrace.py'), '--list', listf, *src,
                            '--part', part], capture_output=True, text=True, encoding='utf-8')
        return p.returncode, (p.stdout + p.stderr).splitlines()


def main():
    ok_all = True
    for name, rows, names, must, *extra in CASES:
        code, lines = run(rows, names, *extra)
        if must is None:
            good = code == 0 and lines[-1:] == ['RESULT PASS'] and not any(l.startswith('FAIL') for l in lines)
        else:
            good = code != 0 and lines[-1:] == ['RESULT FAIL'] and any(re.match(must, l) for l in lines)
        ok_all &= good
        print(('PASS ' if good else 'FAIL ') + name + ('' if good else ': got exit %d %s' % (code, lines[-6:])))
    print('RESULT ' + ('PASS' if ok_all else 'FAIL'))
    sys.exit(0 if ok_all else 1)


if __name__ == '__main__':
    main()
