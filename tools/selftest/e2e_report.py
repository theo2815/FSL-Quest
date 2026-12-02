"""Self-test of how tools/verify.py reads a browser test report merged from CI's shards (UB-11d).
Usage: python -X utf8 tools/selftest/e2e_report.py

CI runs the browser tests on several machines and merges their reports into one file (E2E_REPORT); verify.py web
then reads that file instead of running Playwright. A machine that never reported must not pass as fewer tests:
every test Playwright lists has to be in the report. Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import importlib.util, json, os, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.dont_write_bytecode = True  # no tools/__pycache__ left behind
spec = importlib.util.spec_from_file_location('verify', ROOT / 'tools/verify.py')
verify = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verify)

LISTED = [('shell', 'offline open: the built site opens'), ('gallery', 'ui/Button (en)'), ('gallery', 'ui/Button (fil)')]


def report(tests):
    """A Playwright JSON report holding these (project, title, ok) tests."""
    specs = [{'title': title, 'ok': ok, 'tests': [{'projectName': project, 'annotations': [],
                                                   'results': [{'errors': [] if ok else [{'message': 'boom'}]}]}]}
             for project, title, ok in tests]
    return {'suites': [{'title': 'a.spec.ts', 'specs': specs}]}


def browser_tests(tests):
    """The 'browser tests' line of verify.py web on a merged report holding these tests."""
    with tempfile.TemporaryDirectory() as d:
        path = Path(d) / 'results.json'
        path.write_text(json.dumps(report(tests)), 'utf-8')
        os.environ['E2E_REPORT'] = str(path)
        verify._e2e.clear()
        verify.listed_tests = lambda: LISTED  # what `playwright test --list` would print
        check = dict(verify.web())['browser tests']
        try:
            return check()
        except Exception as e:  # verify.main counts a crash as a FAIL
            return False, ['crashed: %r' % e]


CASES = [
    ('every listed test ran and passed', [(p, t, True) for p, t in LISTED], True),
    ('a shard never reported: one listed test is missing', [(p, t, True) for p, t in LISTED[:2]], False),
    ('a test failed', [(p, t, t != 'ui/Button (fil)') for p, t in LISTED], False),
]


def main():
    ok_all = True
    for name, tests, expect in CASES:
        ok, lines = browser_tests(tests)
        good = ok == expect
        ok_all &= good
        print(('PASS ' if good else 'FAIL ') + name + ('' if good else ': got %s %s' % (ok, lines)))
    # The report the gate merged must exist: no file is a crash (a FAIL), never a pass.
    os.environ['E2E_REPORT'] = str(ROOT / 'no-such-report.json')
    verify._e2e.clear()
    try:
        verify.e2e()
        good = False
    except OSError:
        good = True
    ok_all &= good
    print(('PASS ' if good else 'FAIL ') + 'a missing merged report crashes the check')
    print('RESULT ' + ('PASS' if ok_all else 'FAIL'))
    sys.exit(0 if ok_all else 1)


if __name__ == '__main__':
    main()
