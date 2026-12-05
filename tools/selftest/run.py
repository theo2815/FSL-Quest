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


def edit_json(root, rel, change):
    """Run change(data) on the JSON file rel under the copy, then save that file (S2-02)."""
    f = root / rel
    data = json.loads(f.read_text('utf-8'))
    change(data)
    f.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', 'utf-8')


def standin(root):
    """A stand-in sign that carries a video: a copy of sign-a named sign-standin-1."""
    data = json.loads((root / 'shared/content/signs/sign-a.json').read_text('utf-8'))
    data.update(id='sign-standin-1', media={'video': 'media/standin.mp4'})
    (root / 'shared/content/signs/sign-standin-1.json').write_text(json.dumps(data, indent=2), 'utf-8')


C, R = 'shared/content/', 'shared/rules/'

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
    # S2-02: the content check (tools/content.py) on shared/content.
    ('a lesson that names a sign with no file', lambda r: edit_json(r, C + 'lessons/lesson-alphabet-1.json',
     lambda d: d['signs'].__setitem__(4, 'sign-zz')), r'^FAIL .*lesson-alphabet-1.*sign-zz'),
    ('a sign with no Cebuano meaning', lambda r: edit_json(r, C + 'signs/sign-a.json', lambda d: d['meaning'].pop('ceb')),
     r'^FAIL .*sign-a.*meaning.*ceb'),
    ('a sign with two how-to lines', lambda r: edit_json(r, C + 'signs/sign-a.json', lambda d: d['howTo'].pop()),
     r'^FAIL .*sign-a.*howTo'),
    ('a lesson with 2 signs', lambda r: edit_json(r, C + 'lessons/lesson-alphabet-1.json', lambda d: d.update(signs=d['signs'][:2])),
     r'^FAIL .*lesson-alphabet-1.*3 to 5'),
    ('a topic that names a lesson with no file', lambda r: edit_json(r, C + 'topics/topic-alphabet-1.json',
     lambda d: d['lessons'].append('lesson-nope')), r'^FAIL .*topic-alphabet-1.*lesson-nope'),
    ('a card that names a topic with no file', lambda r: edit_json(r, C + 'cards/alphabet.json',
     lambda d: d['topics'].append('topic-nope')), r'^FAIL .*alphabet.*topic-nope'),
    ('a camera-list entry that names no sign', lambda r: edit_json(r, C + 'camera-list.json',
     lambda d: d['signs'].append({'sign': 'sign-zz', 'state': 'draft'})), r'^FAIL .*camera-list.*sign-zz'),
    ('a sign not draft with no sr17 record', lambda r: edit_json(r, C + 'signs/sign-a.json', lambda d: d.update(draft=False)),
     r'^FAIL .*sign-a.*sr17'),
    ('a stand-in sign with a video', standin, r'^FAIL .*sign-standin-1.*stand-in'),
    ('a sign whose id is not its file name', lambda r: edit_json(r, C + 'signs/sign-a.json', lambda d: d.update(id='sign-x')),
     r'^FAIL .*sign-a\.json.*id'),
    ('a sign with no version', lambda r: edit_json(r, C + 'signs/sign-a.json', lambda d: d.pop('version')),
     r'^FAIL .*sign-a.*version'),
    # S2-18: the Alphabet card holds A to Z once each; the stand-in topics keep the shapes (F-183).
    ('the Alphabet lessons leave out sign-z', lambda r: edit_json(r, C + 'lessons/lesson-alphabet-6.json',
     lambda d: d['signs'].remove('sign-z')), r'^FAIL .*alphabet.*sign-z'),
    ('a letter in two lessons', lambda r: edit_json(r, C + 'lessons/lesson-alphabet-2.json',
     lambda d: d['signs'].__setitem__(0, 'sign-b')), r'^FAIL .*alphabet.*sign-b.*twice'),
    ('a stand-in lesson with 2 signs', lambda r: edit_json(r, C + 'lessons/lesson-standin-everyday-1.json',
     lambda d: d.update(signs=d['signs'][:2])), r'^FAIL .*lesson-standin-everyday-1.*3 to 5'),
    ('a card with no topic', lambda r: edit_json(r, C + 'cards/everyday.json', lambda d: d.update(topics=[])),
     r'^FAIL .*everyday.*topic'),
    # S2-16: the website bundles every JSON file under shared/content, so the check reads every one too.
    ('a sign in a sub-folder', lambda r: (r / C / 'signs/old').mkdir() or shutil.copy2(r / C / 'signs/sign-a.json',
     r / C / 'signs/old/sign-z.json'), r'^FAIL signs/old/sign-z\.json: .*not a content file'),
    # S2-03: the rules check (tools/rules.py) on shared/rules.
    ('a rule file that index.json does not list', lambda r: edit_json(r, R + 'index.json', lambda d: d.update(
        rules=[x for x in d['rules'] if x['id'] != 'points'])), r'^FAIL .*points\.json.*not listed'),
    ('an index.json entry whose file is missing', lambda r: (r / R / 'stars.json').unlink(), r'^FAIL .*stars.*no file'),
    ('a rule file with no example', lambda r: edit_json(r, R + 'stars.json', lambda d: d.update(examples=[])),
     r'^FAIL .*stars\.json.*no example'),
    ('two examples with one name', lambda r: edit_json(r, R + 'stars.json', lambda d: d['examples'][1].update(
        name=d['examples'][0]['name'])), r'^FAIL .*stars\.json.*twice'),
    ('an example with no expect', lambda r: edit_json(r, R + 'stars.json', lambda d: d['examples'][0].pop('expect')),
     r'^FAIL .*stars\.json.*expect'),
    ('an index.json with no rules', lambda r: edit_json(r, R + 'index.json', lambda d: d.update(rules=[])),
     r'^FAIL .*nothing to run'),
    ('an apps value that is not web or android', lambda r: edit_json(r, R + 'index.json', lambda d: d['rules'][0].update(
        apps=['ios'])), r'^FAIL .*apps'),
    ('a number missing from numbers.json', lambda r: edit_json(r, R + 'numbers.json', lambda d: d['stars'].pop('two')),
     r'^FAIL .*numbers.*stars\.two'),
    ('stars not in rising order', lambda r: edit_json(r, R + 'numbers.json', lambda d: d['stars'].update(one=80, two=60)),
     r'^FAIL .*numbers.*stars'),
]


def reviewed(root):
    """Every sign not draft, with a full SR-17 record, and no stand-in (it stays draft, S2-18): what a normal build may hold."""
    for f in (root / C).rglob('*.json'):
        if 'standin' in f.name or f.name in ('everyday.json', 'school.json', 'health.json'):
            f.unlink()
    for f in (root / C / 'signs').glob('*.json'):
        edit_json(root, f.relative_to(root), lambda d: d.update(draft=False, sr17={
            'source': 'Self-test source', 'licence': 'Self-test licence', 'reviewer': 'Self-test reviewer', 'approved': '2026-12-06'}))


# S2-16: tools/content.py --build on a copy of shared/content. (what, how, build, the FAIL line or None for a pass)
BUILDS = [
    ('a draft sign in a normal build', lambda r: None, 'normal', r'^FAIL sign-a: draft sign in a normal build'),
    ('a sign not draft with no sr17 in a normal build', lambda r: edit_json(r, C + 'signs/sign-a.json',
     lambda d: d.update(draft=False)), 'normal', r'^FAIL sign-a: no SR-17 record in a normal build'),
    ('every sign reviewed, in a normal build', reviewed, 'normal', None),
    ('a draft sign in a dev build', lambda r: None, 'dev', None),
    ('a draft camera-list entry in a normal build', lambda r: edit_json(r, C + 'camera-list.json',
     lambda d: d.update(signs=[{'sign': 'sign-a', 'state': 'draft'}])), 'normal',
     r'^FAIL sign-a: camera list entry is draft in a normal build'),
]


def content_build(root, build):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(root / 'tools/content.py'), str(root / C), '--build', build],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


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
        for i, (what, plant, build, expect) in enumerate(BUILDS):
            root = Path(tmp) / ('build%d' % i)
            copy(root)
            plant(root)
            code, out = content_build(root, build)
            ok = (code == 0 and re.search(r'^RESULT PASS$', out, re.M)) if expect is None else (
                code != 0 and re.search(r'^RESULT FAIL$', out, re.M) and re.search(expect, out, re.M))
            results.append((ok, 'content.py --build %s, %s: %s' % (build, what, 'RESULT PASS' if expect is None else '/%s/' % expect)))
            if not ok:
                print(out)
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
