"""Self-test of the Supabase checks in tools/verify.py (S4-02).
Usage: python -X utf8 tools/selftest/supabase.py

Runs the non-Docker Supabase checks (cli pinned, config, no secret) on temporary copies of
supabase/ and .github/workflows/checks.yml: the real files must pass and each planted mistake
must fail. Prints 6 PASS or FAIL lines, then RESULT PASS or RESULT FAIL.
"""
import importlib.util, re, shutil, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location('verify', ROOT / 'tools/verify.py')
verify = importlib.util.module_from_spec(spec)
spec.loader.exec_module(verify)


def copy_inputs(dest):
    shutil.copytree(ROOT / 'supabase', dest / 'supabase',
                    ignore=shutil.ignore_patterns('.temp', '.branches', '__pycache__'))
    wf = dest / '.github/workflows'
    wf.mkdir(parents=True, exist_ok=True)
    shutil.copy2(ROOT / '.github/workflows/checks.yml', wf / 'checks.yml')


def pinned_version():
    m = re.search(r'(?m)^CLI:\s*(\S+)\s*$', (ROOT / 'supabase/AGENTS.md').read_text('utf-8'))
    assert m, 'missing CLI: line in supabase/AGENTS.md'
    return m.group(1)


def replace_once(path, old, new):
    text = path.read_text('utf-8')
    assert text.count(old) == 1, 'expected once in %s: %r' % (path, old)
    path.write_text(text.replace(old, new), 'utf-8')


def run_case(fn, expect_pass, plant=None):
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        copy_inputs(root)
        if plant:
            plant(root)
        try:
            ok, lines = fn(root)
        except Exception as e:
            return False, ['crashed: %r' % e]
        return ok == expect_pass, lines


def main():
    ver = pinned_version()
    cases = [
        ('cli pinned passes on the real files',
         lambda r: verify.supabase_cli_pinned(r, cli_version=ver), True, None),
        ('cli pinned fails when CLI: and checks.yml version: differ',
         lambda r: verify.supabase_cli_pinned(r, cli_version=ver), False,
         lambda r: replace_once(r / 'supabase/AGENTS.md', 'CLI: ' + ver, 'CLI: 0.0.0')),
        ('config passes on the real files',
         lambda r: verify.supabase_config(r), True, None),
        ('config fails when enable_anonymous_sign_ins = true',
         lambda r: verify.supabase_config(r), False,
         lambda r: replace_once(r / 'supabase/config.toml',
                                'enable_anonymous_sign_ins = false',
                                'enable_anonymous_sign_ins = true')),
        ('no secret passes on the real files',
         lambda r: verify.supabase_keys(r), True, None),
        ('no secret fails on a planted JWT line',
         lambda r: verify.supabase_keys(r), False,
         lambda r: (r / 'supabase/planted_secret.txt').write_text(
             'token=eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoic2VydmljZV9yb2xlIn0.c2lnbmF0dXJlLXRleHQ\n', 'utf-8')),
    ]
    ok_all = True
    for name, fn, expect_pass, plant in cases:
        good, lines = run_case(fn, expect_pass, plant)
        ok_all &= good
        print(('PASS ' if good else 'FAIL ') + name + ('' if good else ': %s' % lines))
    print('RESULT ' + ('PASS' if ok_all else 'FAIL'))
    sys.exit(0 if ok_all else 1)


if __name__ == '__main__':
    main()
