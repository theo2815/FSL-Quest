"""Self-test of the shared checks (UB-02). Usage: python -X utf8 tools/selftest/run.py

`verify.py shared` must give RESULT PASS on the real files, and RESULT FAIL, with the expected FAIL line,
on a copy that holds one planted mistake. Each plant is made in a temporary copy; the repo is never changed.
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import json, os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COPY = ['tools', 'shared/tokens', 'shared/text', 'shared/fonts', 'shared/icons', 'shared/rules', 'shared/animations',
        'shared/content',
        # what tools/gen_android.py writes (UB-08, CH-11G)
        'android/ui/src/main/kotlin/theme', 'android/ui/src/main/res/drawable', 'android/data/src/main/kotlin',
        'android/ui/src/main/kotlin/BaoKeys.kt']


def edit(root, key, change):
    """Run change(entry, data) on the text file that holds key, then save that file."""
    for f in sorted((root / 'shared/text').glob('*.json')):
        data = json.loads(f.read_text('utf-8'))
        if key in data:
            change(data[key], data)
            f.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', 'utf-8')
            return
    raise KeyError('no text key %s: pick another key for this plant' % key)


def second_file(root):
    """Copy the brand entry into session.json as well, so one key is in two files."""
    brand = json.loads((root / 'shared/text/common.json').read_text('utf-8'))['brand']
    edit(root, 's12.ins', lambda e, d: d.__setitem__('brand', brand))


PLANTS = [  # (what is planted, how, the FAIL line verify.py must print)
    ('a missing Cebuano line', lambda r: edit(r, 's01.title', lambda e, d: e.pop('ceb')), r'^FAIL .*s01\.title.*ceb'),
    ('a slot in one language only', lambda r: edit(r, 's01.title', lambda e, d: e.update(en=e['en'] + ' {name}')),
     r'^FAIL .*s01\.title.*slot'),
    ('a 13-word instruction', lambda r: edit(r, 's12.ins', lambda e, d: e.update(
        en='Watch the sign closely, then tap Next when you are ready to go.')), r'^FAIL .*s12\.ins.*13 words'),
    ('an instruction with no icon', lambda r: edit(r, 's12.ins', lambda e, d: e.update(icon=None)),
     r'^FAIL .*s12\.ins.*no icon'),
    ('the word "score" on a lesson line', lambda r: edit(r, 's12.ins', lambda e, d: e.update(en=e['en'] + ' score')),
     r'^FAIL .*s12\.ins.*score'),
    ('"proficient" on a certificate line', lambda r: edit(r, 'cert.title', lambda e, d: e.update(
        fil=e['fil'] + ' proficient')), r'^FAIL .*cert\.title.*proficient'),
    ('a colour pair under 4.5', lambda r: (r / 'shared/tokens/pairs.txt').open('a', encoding='utf-8').write(
        '\nc-island-5 c-surface normal\n'), r'^FAIL c-island-5 on c-surface'),
    ('one key in two files', second_file, r'^FAIL .*brand.*common\.json.*session\.json'),
    ('a wrong text example', lambda r: (r / 'shared/rules/text-examples.json').write_text(
        (r / 'shared/rules/text-examples.json').read_text('utf-8').replace('"Welcome back, Ana"', '"Welcome back, Bao"'),
        'utf-8'), r'^FAIL fill "Welcome back, \{name\}" gives "Welcome back, Ana"'),
    ('a colour changed in tokens.css with no new run', lambda r: tokens(r, '--p-teal: #0B6E76;', '--p-teal: #0B6E77;'),
     r'^FAIL android/ui/src/main/kotlin/theme/Tokens\.kt is not what tools/gen_android\.py writes'),
    ('a token in a form the generator does not know', lambda r: tokens(r, '--space-8: 4rem;', '--space-8: 4rem;\n  --space-9: 4vw;'),
     r'^FAIL --space-9: no rule for the value "4vw"'),
]


def tokens(root, old, new):
    css = root / 'shared/tokens/tokens.css'
    text = css.read_text('utf-8')
    assert text.count(old) == 1, old
    css.write_text(text.replace(old, new), 'utf-8')


def verify(root):
    # FSLQ_IN_SELFTEST: verify.py shared leaves out this self-test, which would otherwise run itself without end
    p = subprocess.run([sys.executable, '-X', 'utf8', str(root / 'tools/verify.py'), 'shared'],
                       capture_output=True, text=True, encoding='utf-8', env={**os.environ, 'FSLQ_IN_SELFTEST': '1'})
    return p.returncode, p.stdout + p.stderr


def copy(dest):
    for part in COPY:
        if (ROOT / part).is_file():
            (dest / part).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / part, dest / part)
        else:
            shutil.copytree(ROOT / part, dest / part, ignore=shutil.ignore_patterns('__pycache__'))


def main():
    results = []
    with tempfile.TemporaryDirectory() as tmp:
        good = Path(tmp) / 'good'
        copy(good)
        code, out = verify(good)
        ok = code == 0 and re.search(r'^RESULT PASS$', out, re.M) and not re.search(r'^FAIL', out, re.M)
        results.append((ok, 'the real files give RESULT PASS and no FAIL line'))
        if not ok:
            print(out)
        for i, (what, plant, expect) in enumerate(PLANTS):
            root = Path(tmp) / ('plant%d' % i)
            copy(root)
            plant(root)
            code, out = verify(root)
            ok = code != 0 and re.search(r'^RESULT FAIL$', out, re.M) and re.search(expect, out, re.M)
            results.append((ok, 'planted %s: RESULT FAIL with a line like /%s/' % (what, expect)))
            if not ok:
                print(out)
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
