"""Self-test of the shared checks (UB-02). Usage: python -X utf8 tools/selftest/run.py [--filter <words>]

`verify.py shared` must give RESULT PASS on the real files, and RESULT FAIL, with the expected FAIL line,
on a copy that holds one planted mistake. Each plant is made in a temporary copy; the repo is never changed.
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL. --filter runs only the cases whose line holds the
words (any case), for a quick check while working; verify.py always runs them all.
"""
import hashlib, json, os, re, shutil, subprocess, sys, tempfile, textwrap
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COPY = ['tools', 'shared/tokens', 'shared/text', 'shared/fonts', 'shared/icons', 'shared/rules', 'shared/animations',
        'shared/content', 'shared/models', 'shared/media', '.gitignore',  # S2-31b: the size check and the ignored-secrets check
        '.github/workflows',  # S2-33: tools/workflows.py
        'supabase',  # S4-05/S4-06: rules.py, reqtrace.py --part server, supabase_keys and deps.py (functions); S4-09: generated/
        'shared/api',  # S4-09: tools/api.py
        # S3-17: the ml examples check; the code files only, so ml/data/ (hand points) is never copied
        'ml/features.py', 'ml/judge.py', 'ml/build_checker.py', 'ml/test_examples.py',
        # what tools/gen_android.py writes (UB-08, CH-11G)
        'android/ui/src/main/kotlin/theme', 'android/ui/src/main/res/drawable', 'android/data/src/main/kotlin',
        'android/ui/src/main/kotlin/BaoKeys.kt',
        'web/camera-list.json', 'android/camera-list.json']  # S3-31aw, S3-31a: each app's own camera list, which tools/content.py also checks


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


def workflow(root, name, old, new):
    """Replace old, which must be there once, in .github/workflows/<name> of the copy (S2-33)."""
    f = root / '.github/workflows' / name
    text = f.read_text('utf-8')
    assert text.count(old) == 1, old
    f.write_text(text.replace(old, new), 'utf-8')


def standin(root):
    """A stand-in sign that carries a video: a copy of sign-a named sign-standin-1."""
    data = json.loads((root / 'shared/content/signs/sign-a.json').read_text('utf-8'))
    data.update(id='sign-standin-1', media={'video': 'media/standin.mp4'})
    (root / 'shared/content/signs/sign-standin-1.json').write_text(json.dumps(data, indent=2), 'utf-8')


C, R, M, MO = 'shared/content/', 'shared/rules/', 'shared/media/', 'shared/models/'


def noscreen(root, en):
    """A label with no screen in common.json, the same line in all three languages (S2-31b)."""
    edit_json(root, 'shared/text/common.json', lambda d: d.__setitem__('plant.noscreen', {
        'kind': 'label', 'icon': None, 'en': en, 'fil': en, 'ceb': en}))


def entry(name, data, sha=None):
    return {'path': name, 'bytes': len(data), 'sha256': sha or hashlib.sha256(data).hexdigest()}


def media(root, files, listed, folder=M):
    """Write files (name under the folder: bytes) and a list.json that holds the entries listed (S2-31b, S3-15a)."""
    for name, data in files.items():
        (root / folder / name).write_bytes(data)
    (root / folder / 'list.json').write_text(json.dumps({'version': 1, 'files': listed}), 'utf-8')


def drop_line(root, line):
    f = root / '.gitignore'
    f.write_text(''.join(l for l in f.read_text('utf-8').splitlines(True) if l.strip() != line), 'utf-8')


def append_text(root, rel, text):
    f = root / rel
    f.parent.mkdir(parents=True, exist_ok=True)
    with f.open('a', encoding='utf-8') as fh:
        fh.write(text)


def write_text(root, rel, text):
    f = root / rel
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(text, 'utf-8')

PLANTS = [  # (what is planted, how, the FAIL line verify.py must print)
    # S4-09: the contract with the server (tools/api.py, tools/gen_server.py).
    ('an API error code with no text key', lambda r: edit_json(r, 'shared/api/errors.json', lambda d: d['errors'].append(
        {'code': 'missing_code', 'sqlstate': 'PT499', 'http': 499, 'textKey': 'err.missing_code', 'where': 'sql', 'when': 'test'})),
     r'^FAIL .*err\.missing_code'),
    ('a missing API example file', lambda r: (r / 'shared/api/delete-account.json').unlink(), r'^FAIL .*delete-account\.json'),
    ('an unmarked dynamic value in an API example', lambda r: edit_json(r, 'shared/api/sync-progress.json',
     lambda d: d['examples'][0]['reply']['best'][0].update(changedAt='$any:unknown')), r'^FAIL .*\$any:unknown'),
    ('stale supabase/generated/numbers.sql', lambda r: append_text(r, 'supabase/generated/numbers.sql', '-- stale\n'),
     r'^FAIL supabase/generated/numbers\.sql is not what tools/gen_server\.py writes'),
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
    # S3-05a: Sign Check numbers in numbers.json (F-242).
    ('signCheck missing', lambda r: edit_json(r, R + 'numbers.json', lambda d: d.pop('signCheck')),
     r'^FAIL .*numbers.*signCheck is missing'),
    ('a first-download limit under the short one', lambda r: edit_json(r, R + 'numbers.json', lambda d: d['signCheck'].update(firstLoadLimitSeconds=5)),
     r'^FAIL .*numbers.*signCheck\.firstLoadLimitSeconds is 5, under loadLimitSeconds 10'),
    ('a camera-off limit over 1 second', lambda r: edit_json(r, R + 'numbers.json', lambda d: d['signCheck'].update(cameraOffWithinMs=2000)),
     r'^FAIL .*numbers.*signCheck\.cameraOffWithinMs is 2000, over 1000'),
    ('a too-dark number over 1', lambda r: edit_json(r, R + 'numbers.json', lambda d: d['signCheck'].update(tooDarkBelow=1.5)),
     r'^FAIL .*numbers.*signCheck\.tooDarkBelow'),
    ('an edge margin written as a whole number', lambda r: edit_json(r, R + 'numbers.json', lambda d: d['signCheck'].update(edgeMargin=0)),
     r'^FAIL .*numbers.*signCheck\.edgeMargin is 0, not float'),
    # S2-31b: lines with no screen are checked too (F-071); the size budget and the media list (F-044); key files ignored (F-072).
    ('a score word on a line with no screen', lambda r: noscreen(r, 'Accuracy score {n}'),
     r'^FAIL plant\.noscreen \(no screen, en\): "Accuracy"'),
    ('"fluent" on a line with no screen', lambda r: noscreen(r, 'Fluent in FSL'),
     r'^FAIL plant\.noscreen \(no screen, en\): "Fluent"'),
    ('a file over 25 MiB', lambda r: (r / M / 'big.bin').write_bytes(bytes(26 * 1024 * 1024)),
     r'^FAIL shared/media/big\.bin: over 25 MiB'),
    ('media outside shared/media', lambda r: (r / C / 'clip.mp4').write_bytes(b'clip'),
     r'^FAIL shared/content/clip\.mp4: media outside shared/media/'),
    ('a media file not in the list', lambda r: media(r, {'a.webm': b'webm'}, []),
     r'^FAIL shared/media/a\.webm: not in shared/media/list\.json'),
    ('a list entry with a wrong hash', lambda r: media(r, {'a.webm': b'webm'}, [entry('a.webm', b'webm', '0' * 64)]),
     r'^FAIL shared/media/a\.webm: hash differs from the list'),
    ('a list entry with no file', lambda r: media(r, {}, [entry('gone.webm', b'gone')]),
     r'^FAIL shared/media/gone\.webm: in the list, no file'),
    ('shared files over the size budget', lambda r: media(r, {'a.webm': bytes(2000)}, [entry('a.webm', bytes(2000))]),
     r'^FAIL shared files: .* over the 150 MiB budget', {'FSLQ_SIZE_BUDGET': '1000'}),
    # S3-15a: shared/models has its own hash list, and a wasm file never enters the repo (F-249, F-284).
    ('a model file not in the models list', lambda r: media(r, {'hand.task': b'hand'}, [], MO),
     r'^FAIL shared/models/hand\.task: not in shared/models/list\.json'),
    ('a models list entry with a wrong hash', lambda r: media(r, {'hand.task': b'hand'}, [entry('hand.task', b'swap')], MO),
     r'^FAIL shared/models/hand\.task: hash differs from the list'),
    ('a models list entry with no file', lambda r: media(r, {}, [entry('gone.task', b'gone')], MO),
     r'^FAIL shared/models/gone\.task: in the list, no file'),
    ('a wasm file in the repo', lambda r: (r / MO / 'x.wasm').write_bytes(b'wasm'),
     r'^FAIL shared/models/x\.wasm: a wasm file never enters the repo'),
    ('a wasm file under another name', lambda r: media(r, {'x.bin': b'\x00asm\x01\x00\x00\x00'},
                                                       [entry('x.bin', b'\x00asm\x01\x00\x00\x00')], MO),
     r'^FAIL shared/models/x\.bin: a wasm file never enters the repo'),
    ('.dev.vars not ignored', lambda r: drop_line(r, '.dev.vars'), r'^FAIL \.gitignore: no line \.dev\.vars'),
    # S2-33: the workflow rules of tools/workflows.py (F-017).
    ('an unpinned action in checks.yml', lambda r: workflow(r, 'checks.yml', re.search(
        r'actions/checkout@\w+ # v7\n        with:\n          fetch-depth: 0\n', (r / '.github/workflows/checks.yml').read_text(
            'utf-8'))[0], 'actions/checkout@v7\n        with:\n          fetch-depth: 0\n'),
     r'^FAIL checks\.yml:\d+: action not pinned to a commit: actions/checkout@v7$'),
    ('deploy.yml on push', lambda r: workflow(r, 'deploy.yml', '\non:\n', '\non:\n  push:\n'),
     r'^FAIL deploy\.yml:\d+: trigger not allowed: push$'),
    ('deploy.yml started by hand', lambda r: workflow(r, 'deploy.yml', '\non:\n', '\non:\n  workflow_dispatch:\n'),
     r'^FAIL deploy\.yml:\d+: trigger not allowed: workflow_dispatch$'),
    ('checks.yml naming the token', lambda r: workflow(r, 'checks.yml', '\npermissions:\n', '\n# CLOUDFLARE_API_TOKEN\npermissions:\n'),
     r'^FAIL checks\.yml:\d+: CLOUDFLARE_API_TOKEN outside deploy\.yml$'),
    ('a deploy job with no environment', lambda r: workflow(r, 'deploy.yml', '    environment: page-main\n', ''),
     r'^FAIL deploy\.yml:\d+: CLOUDFLARE_API_TOKEN in a job with no environment:$'),
    ('permissions: write-all', lambda r: workflow(r, 'checks.yml', '\npermissions:\n  contents: read\n', '\npermissions: write-all\n'),
     r'^FAIL checks\.yml:\d+: permissions too wide: write-all$'),
    ('a branch name in a run: line', lambda r: workflow(r, 'deploy.yml', '      - run: npm run build\n',
     '      - run: echo ${{ github.event.workflow_run.head_branch }}\n      - run: npm run build\n'),
     r'^FAIL deploy\.yml:\d+: a run: line reads github\.event\.workflow_run\.head_branch$'),
    # S2-33 review: what text matching alone let through.
    ('a deploy if: widened with ||', lambda r: workflow(r, 'deploy.yml', "== 'on'\n", "== 'on' || true\n"),
     r"^FAIL deploy\.yml:\d+: the deploy job's if: is not exactly the four conditions joined by &&$"),
    ('a trigger filter met only by a comment', lambda r: workflow(r, 'deploy.yml', '    branches: [main]\n',
     '    branches: [main, other] # branches: [main]\n'), r'^FAIL deploy\.yml:\d+: the trigger lacks the line branches: \[main\]$'),
    ('a trigger indented four spaces', lambda r: workflow(r, 'deploy.yml', '\non:\n  workflow_run:\n    workflows: [checks]\n'
     '    types: [completed]\n    branches: [main]\n', '\non:\n    push:\n    workflow_run:\n      workflows: [checks]\n'
     '      types: [completed]\n      branches: [main]\n'),
     r'^FAIL deploy\.yml:\d+: trigger not allowed: push$'),
    ('a quoted write permission', lambda r: workflow(r, 'checks.yml', '  contents: read\n', "  contents: read\n  id-token: 'write'\n"),
     r"^FAIL checks\.yml:\d+: permissions too wide: id-token: 'write'$"),
    ('a plain run: value holding ": "', lambda r: workflow(r, 'deploy.yml', '      - run: npm run build\n',
     '      - run: echo a: b\n      - run: npm run build\n'), r'^FAIL deploy\.yml:\d+: a plain run: value holds ": ", not valid YAML$'),
    # S4-06 (F-309): the key scan of supabase/ and .branches ignored.
    ('a Supabase secret key in config.toml', lambda r: append_text(r, 'supabase/config.toml', '\n# sb_secret_' + 'A' * 30 + '\n'),
     r'^FAIL supabase/config\.toml:\d+: a Supabase secret key \(sb_secret_\)$'),
    ('a Google client secret in AGENTS.md', lambda r: append_text(r, 'supabase/AGENTS.md', '\nGOCSPX-' + 'A' * 28 + '\n'),
     r'^FAIL supabase/AGENTS\.md:\d+: a Google client secret \(GOCSPX-\)$'),
    ('a JWT in seed.sql', lambda r: write_text(r, 'supabase/seed.sql',
     '-- eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoic2VydmljZV9yb2xlIn0.c2lnbmF0dXJlLXRleHQ\n'),
     r'^FAIL supabase/seed\.sql:\d+: a token that looks like a JWT$'),
    ('a private key block in the function folder', lambda r: write_text(r, 'supabase/functions/delete-account/key.txt',
     '-----BEGIN PRIVATE KEY-----\n'),
     r'^FAIL supabase/functions/delete-account/key\.txt:\d+: a private key block$'),
    ('a literal secret in config.toml', lambda r: append_text(r, 'supabase/config.toml',
     '\n[auth.external.google]\nsecret = "abcd1234efgh"\n'),
     r'^FAIL supabase/config\.toml:\d+: a literal value for secret \(use env\(NAME\)\)$'),
    ('.branches not ignored', lambda r: drop_line(r, 'supabase/.branches/'),
     r'^FAIL \.gitignore: no line supabase/\.branches/$'),
    # S4-06 (F-308, F-378, F-385): workflow rules R7 to R9.
    ('a secrets. reference in checks.yml', lambda r: workflow(r, 'checks.yml', '\npermissions:\n  contents: read\n',
     '\npermissions:\n  contents: read\nenv:\n  LEAK: ${{ secrets.SUPABASE_ACCESS_TOKEN }}\n'),
     r'^FAIL checks\.yml:\d+: secrets\.SUPABASE_ACCESS_TOKEN outside deploy\.yml$'),
    ('a secrets. reference in a deploy.yml job with no environment', lambda r: workflow(r, 'deploy.yml',
     '          DEPLOY_URL: ${{ needs.deploy.outputs.url }}\n',
     '          DEPLOY_URL: ${{ needs.deploy.outputs.url }}\n          LEAK: ${{ secrets.LEAK }}\n'),
     r'^FAIL deploy\.yml:\d+: secrets\.LEAK in a job with no environment:$'),
    ('push on any ref', lambda r: workflow(r, 'checks.yml', "  push:\n    branches: ['**']\n", '  push:\n'),
     r'^FAIL checks\.yml:\d+: push has no branches: filter$'),
    ('a tags filter on push', lambda r: workflow(r, 'checks.yml', "    branches: ['**']\n",
     "    branches: ['**']\n    tags: ['*']\n"),
     r'^FAIL checks\.yml:\d+: push has a tags: filter$'),
    ('npm ci without --ignore-scripts', lambda r: workflow(r, 'deploy.yml',
     '      - run: npm ci --ignore-scripts\n        working-directory: web\n      # The preview is a dev build',
     '      - run: npm ci\n        working-directory: web\n      # The preview is a dev build'),
     r'^FAIL deploy\.yml:\d+: npm ci without --ignore-scripts$'),
    # S3-06a (F-240, F-263): verify.py shared runs tools/rules.py on shared/rules/signcheck/.
    ('a signcheck file with no hands claim', lambda r: signcheck_write(r, lambda d: d.pop('hands')),
     r'^FAIL signcheck/planted\.json: hands is missing'),
    # hand-trace (FR-49): a frame's aspect, when given, is a number above 0.
    ('a signcheck frame with an aspect of 0',
     lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['frames'][0].update(aspect=0)),
     r'^FAIL signcheck/planted\.json: a held A matches: frames\[0\]\.aspect must be a number above 0$'),
    # RG-5b: a version 2 entry's spread is 63 numbers above 0, and it comes with a depthWeight.
    ('a signcheck checker with a spread of 62 numbers',
     lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(spread=[1] * 62, depthWeight=0)),
     r'^FAIL signcheck/planted\.json: a held A matches: checker\.spread must be 63 numbers of at least 0\.000001$'),
    ('a signcheck checker with a spread and no depthWeight',
     lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(spread=[1] * 63)),
     r'^FAIL signcheck/planted\.json: a held A matches: checker: spread and depthWeight come together \(version 2\)$'),
    # S3-06b (F-259, F-435): workflows.py R10 checks checks.yml's all-jobs pattern.
    ('the all-jobs pattern without ml/ and supabase/',
     lambda r: workflow(r, 'checks.yml', r'shared/|tools/|\.github/|supabase/|ml/', r'shared/|tools/|\.github/'),
     r'^FAIL checks\.yml:\d+: the all-jobs pattern lacks ml/ and supabase/'),
    # deploy-order-fix: workflows.py R11, an older deploy never cancels or replaces a newer one.
    ('a deploy queue that keeps only one waiting run', lambda r: workflow(r, 'deploy.yml', '  queue: max\n', ''),
     r"^FAIL deploy\.yml:\d+: the workflow's concurrency: is not exactly group: deploy, queue: max$"),
    ('a deploy job with a queue of its own', lambda r: workflow(r, 'deploy.yml', '    needs: deploy\n',
     '    needs: deploy\n    concurrency:\n      group: deploy\n'),
     r'^FAIL deploy\.yml:\d+: a job has a concurrency: of its own$'),
    ('a deploy step that runs whatever the order step says', lambda r: workflow(r, 'deploy.yml',
     "        if: steps.order.outputs.deploy == 'yes'\n", ''),
     r"^FAIL deploy\.yml:\d+: the deploy step lacks the line if: steps\.order\.outputs\.deploy == 'yes'$"),
    ('an order step that asks the wrong way round', lambda r: workflow(r, 'deploy.yml',
     '--is-ancestor "$mine" "$live"', '--is-ancestor "$live" "$mine"'),
     r'^FAIL deploy\.yml:\d+: the step before the deploy step is not the order step, word for word$'),
    ('an order step that reads another site', lambda r: workflow(r, 'deploy.yml',
     '          SITE: ${{ vars.DEPLOY_URL }}\n', '          SITE: https://example.invalid\n'),
     r'^FAIL deploy\.yml:\d+: the step before the deploy step is not the order step, word for word$'),
    ('a check of the site after a skipped deploy', lambda r: workflow(r, 'deploy.yml',
     "    if: needs.deploy.outputs.deployed == 'yes'\n", ''),
     r"^FAIL deploy\.yml:\d+: a job after the deploy lacks the line if: needs\.deploy\.outputs\.deployed == 'yes'$"),
    ('a deployed output that always says yes', lambda r: workflow(r, 'deploy.yml',
     'deployed: ${{ steps.order.outputs.deploy }}', "deployed: 'yes'"),
     r'^FAIL deploy\.yml:\d+: the deploy job lacks the output deployed: '),
    ('a second way to deploy', lambda r: workflow(r, 'deploy.yml', '      - run: npm run build\n',
     '      - run: npx wrangler pages deploy build\n      - run: npm run build\n'),
     r'^FAIL deploy\.yml:\d+: wrangler outside the deploy step$'),
    ('a deploy that checks out one commit only', lambda r: workflow(r, 'deploy.yml', '          fetch-depth: 0\n', ''),
     r'^FAIL deploy\.yml:\d+: the deploy job does not check out the whole history \(fetch-depth: 0\)$'),
]


def reviewed(root):
    """Every sign not draft, with a full SR-17 record, and no stand-in (it stays draft, S2-18): what a normal build may hold."""
    for f in (root / C).rglob('*.json'):
        if 'standin' in f.name or f.name in ('everyday.json', 'school.json', 'health.json'):
            f.unlink()
    for f in (root / C / 'signs').glob('*.json'):
        edit_json(root, f.relative_to(root), lambda d: d.update(draft=False, sr17={
            'source': 'Self-test source', 'licence': 'Self-test licence', 'reviewer': 'Self-test reviewer', 'approved': '2026-12-06'}))


def checker_file(root, signs, version=1):
    f = root / 'shared/models/checker.json'
    if signs is None:
        f.unlink(missing_ok=True)
        return
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps({'version': version, 'signs': signs}, indent=2) + '\n', 'utf-8')


def net_file(root, change=lambda d: None):
    d = net_good()
    change(d)
    (root / 'shared/models/checker.json').write_text(json.dumps(d) + '\n', 'utf-8')


def camera(root, signs):
    (root / C / 'camera-list.json').write_text(json.dumps({'version': 1, 'signs': signs}, indent=2) + '\n', 'utf-8')
    for app in ('web', 'android'):  # the cross-check cases test the shared list alone
        (root / app / 'camera-list.json').unlink(missing_ok=True)


def web_list(root, signs):
    (root / 'web/camera-list.json').write_text(json.dumps({'version': 1, 'signs': signs}, indent=2) + '\n', 'utf-8')


def android_list(root, signs):
    (root / 'android/camera-list.json').write_text(json.dumps({'version': 1, 'signs': signs}, indent=2) + '\n', 'utf-8')


OK = {'kind': 'hold', 'passLine': 0.2, 'gap': 0.05, 'holdMs': 500, 'lookAlikes': ['sign-b'], 'examples': [[0.0, 0.1]]}
OK_MOVE = {**OK, 'kind': 'move', 'holdMs': 0, 'pathExamples': [[[0.0, 0.0] for _ in range(16)]], 'minMove': 0.12}
V2 = {**OK, 'spread': [1] * 63, 'depthWeight': 0}


def net_good():
    """A well-formed version 3 checker of two letters and three hidden units (SC-SMARTER-2a)."""
    return {'version': 3, 'letters': ['sign-a', 'sign-b'], 'mean': [0] * 81, 'spread': [1] * 81,
            'hidden': {'weights': [[0] * 81 for _ in range(3)], 'bias': [0] * 3},
            'output': {'weights': [[0] * 3 for _ in range(2)], 'bias': [0] * 2}, 'passLine': 0.6,
            'hold': {'holdMs': 1000, 'forgiveMs': 250, 'minGood': 5, 'goodShare': 0.75, 'leadMs': 2000}}


def with_moves(d, **changes):
    """The checker with a good moves part (SC-MOVE-1), then changes to that part."""
    d['moves'] = {'maxMs': 4000, 'gapMs': 500, 'restMs': 500, 'step': 0.2, 'cost': 0.7, 'minMove': 2.5, 'maxMove': 9, 'maxBefore': 0.8, 'handLine': 0.5, 'signs': [
        {'sign': 'sign-j', 'point': 20, 'strokes': [[0, 1], [1, 0], [0, -1]], 'passLine': 0.6,
         'minShare': [0.1, 0.1, 0.1], 'minCos': 0.6, 'minBend': [0.2, 0], 'minPalm': -1, 'hand': {'weights': [0] * 35, 'bias': 1}}]}
    d['moves'].update(changes)
    return d['moves']


# SC-SMARTER-2a: what breaks a version 3 checker: (what, change, the problem as a regex); the same in checker.json and in a case file
NET_FAULTS = [
    ('a letter twice', lambda d: d.update(letters=['sign-a', 'sign-a']), r'letters holds sign-a twice'),
    ('an unknown letter', lambda d: d.update(letters=['sign-a', 'sign-zz']), r'letters names sign-zz, which has no sign file'),
    ('a letter that is no sign id', lambda d: d.update(letters=['sign-a', 'B']), r'letters\[1\] is "B", which does not match .*'),
    ('no spread', lambda d: d.pop('spread'), r'spread is missing'),
    ('no hold numbers', lambda d: d.pop('hold'), r'hold is missing'),
    ('no forgiveMs', lambda d: d['hold'].pop('forgiveMs'), r'hold\.forgiveMs is missing'),
    ('a field with no name in the shape', lambda d: d.update(gap=1), r'gap is a field the shape does not name'),
    ('80 means', lambda d: d.update(mean=[0] * 80), r'mean has 80 items, the shape needs 81'),
    ('a spread of 0', lambda d: d.update(spread=[0] + [1] * 80), r'spread\[0\] is 0, under 1e-06'),
    ('a hidden unit of 80 weights', lambda d: d['hidden']['weights'][1].pop(), r'hidden\.weights\[1\] has 80 items, the shape needs 81'),
    ('a hidden bias too few', lambda d: d['hidden']['bias'].pop(), r'hidden\.bias has 2 numbers, not 3'),
    ('an output row of the wrong size', lambda d: d['output']['weights'][1].pop(), r'output\.weights\[1\] has 2 numbers, not 3'),
    ('an output row too few', lambda d: d['output']['weights'].pop(), r'output\.weights has 1 rows, not 2'),
    ('an output bias too many', lambda d: d['output']['bias'].append(0), r'output\.bias has 3 numbers, not 2'),
    ('a weight that is text', lambda d: d['output']['bias'].__setitem__(0, '0'), r'output\.bias\[0\] is not of type number'),
    ('a number too big for a float', lambda d: d['mean'].__setitem__(0, 10 ** 400), r'mean\[0\] is not of type number'),
    ('a pass line over 1', lambda d: d.update(passLine=1.01), r'passLine is over 1'),
    ('a pass line under 0.5', lambda d: d.update(passLine=0.4), r'passLine is 0\.4, under 0\.5'),
    ('a hold of 0 ms', lambda d: d['hold'].update(holdMs=0), r'hold\.holdMs is 0, not above 0'),
    ('a move sign that is also a letter', lambda d: with_moves(d)['signs'][0].update(sign='sign-a'), r'moves\.signs names sign-a twice, or as a letter too'),
    ('a move sign twice', lambda d: (lambda s: s.append(s[0]))(with_moves(d)['signs']), r'moves\.signs names sign-j twice, or as a letter too'),
    ('a move sign with no sign file', lambda d: with_moves(d)['signs'][0].update(sign='sign-zz'), r'moves\.signs names sign-zz, which has no sign file'),
    ('no move sign', lambda d: with_moves(d, signs=[]), r'moves\.signs has 0 items, the shape needs at least 1'),
    ('a move of 0 ms', lambda d: with_moves(d, maxMs=0), r'moves\.maxMs is 0, not above 0'),
    ('a move of over 10 seconds', lambda d: with_moves(d, maxMs=10001), r'moves\.maxMs is over 10000'),
    ('a move cost over 1', lambda d: with_moves(d, cost=1.5), r'moves\.cost is over 1'),
    ('a move of no size', lambda d: with_moves(d, minMove=0), r'moves\.minMove is 0, not above 0'),
    ('a hand line over 1', lambda d: with_moves(d, handLine=1.5), r'moves\.handLine is over 1'),
    ('two strokes', lambda d: with_moves(d)['signs'][0]['strokes'].pop(), r'moves\.signs\[0\]\.strokes has 2 items, the shape needs 3'),
    ('a stroke of 3 numbers', lambda d: with_moves(d)['signs'][0]['strokes'][2].append(0), r'moves\.signs\[0\]\.strokes\[2\] has 3 items, the shape needs 2'),
    ('a stroke of length 2', lambda d: with_moves(d)['signs'][0]['strokes'].__setitem__(1, [2, 0]), r'moves\.signs\[0\]\.strokes\[1\] is not of length 1'),
    ('a bend over 1', lambda d: with_moves(d)['signs'][0].update(minBend=[0, 1.5]), r'moves\.signs\[0\]\.minBend is over 1'),
    ('a bend under 0', lambda d: with_moves(d)['signs'][0].update(minBend=[-0.5, 0]), r'moves\.signs\[0\]\.minBend\[0\] is -0\.5, under 0'),
    ('a stroke share over 1', lambda d: with_moves(d)['signs'][0].update(minShare=[0.1, 1.5, 0.1]), r'moves\.signs\[0\]\.minShare is over 1'),
    ('two stroke shares', lambda d: with_moves(d)['signs'][0]['minShare'].pop(), r'moves\.signs\[0\]\.minShare has 2 items, the shape needs 3'),
    ('no rest in a move', lambda d: with_moves(d).pop('restMs'), r'moves\.restMs is missing'),
    ('a point of the hand over 20', lambda d: with_moves(d)['signs'][0].update(point=21), r'moves\.signs\[0\]\.point is not a point of the hand, 0 to 20'),
    ('a move pass line of 0', lambda d: with_moves(d)['signs'][0].update(passLine=0), r'moves\.signs\[0\]\.passLine is 0, not above 0'),
    ('34 hand weights', lambda d: with_moves(d)['signs'][0]['hand']['weights'].pop(), r'moves\.signs\[0\]\.hand\.weights has 34 items, the shape needs 35'),
    ('a good share over 1', lambda d: d['hold'].update(goodShare=75), r'hold\.goodShare is over 1'),
    ('no leadMs', lambda d: d['hold'].pop('leadMs'), r'hold\.leadMs is missing'),
    ('a lead of over 10 seconds', lambda d: d['hold'].update(leadMs=10001), r'hold\.leadMs is over 10000'),
    ('half a good frame', lambda d: d['hold'].update(minGood=4.5), r'hold\.minGood is not of type integer'),
]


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
    # S3-06b (F-241, F-428): shared/models/checker.json shape and camera-list cross-check.
    ('a passed sign with its checker entry',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]), checker_file(r, {'sign-a': OK})), 'dev', None),
    ('a draft camera-list sign with no checker file',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'draft'}]), checker_file(r, None)), 'dev', None),
    ('a passed sign with no checker file',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]), checker_file(r, None)), 'dev',
     r'^FAIL sign-a: passed on the camera list and has no checker entry'),
    # OS-4 (owner, 2026-12-11): a checker entry may sit dormant; the camera list alone switches a sign on.
    ('a dormant checker entry, its sign not on the camera list',
     lambda r: (camera(r, []), checker_file(r, {'sign-a': OK})), 'dev', None),
    ('a draft camera-list sign with no checker entry beside a dormant one',
     lambda r: (camera(r, [{'sign': 'sign-b', 'state': 'passed'}]), checker_file(r, {'sign-a': OK})), 'dev',
     r'^FAIL sign-b: passed on the camera list and has no checker entry'),
    # RG-5b: version 2 entries carry spread and depthWeight; version 1 entries carry neither.
    ('a version 2 checker entry', lambda r: (camera(r, []), checker_file(r, {'sign-a': V2}, 2)), 'dev', None),
    ('a version 2 checker entry with no spread',
     lambda r: (camera(r, []), checker_file(r, {'sign-a': {k: v for k, v in V2.items() if k != 'spread'}}, 2)), 'dev',
     r'^FAIL checker\.json: signs\.sign-a\.spread is missing'),
    ('a version 1 checker entry with a depthWeight',
     lambda r: (camera(r, []), checker_file(r, {'sign-a': {**OK, 'depthWeight': 0}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-a\.depthWeight is only for version 2'),
    ('a checker of version 4', lambda r: (camera(r, []), checker_file(r, {'sign-a': V2}, 4)), 'dev',
     r'^FAIL checker\.json: version is 4, not one of 1, 2, 3'),
    ('a version 3 checker, a letter of it on a camera list',
     lambda r: (camera(r, [{'sign': 'sign-b', 'state': 'passed'}]), net_file(r)), 'dev', None),
    ('a passed sign that is no letter of a version 3 checker',
     lambda r: (camera(r, [{'sign': 'sign-c', 'state': 'passed'}]), net_file(r)), 'dev',
     r'^FAIL sign-c: passed on the camera list and has no checker entry'),
    ('a version 3 checker with entries', lambda r: (camera(r, []), checker_file(r, {'sign-a': V2}, 3)), 'dev',
     r'^FAIL checker\.json: signs is a field the shape does not name'),
    ('a version 3 checker with a weight of 1e999', lambda r: (camera(r, []), write_text(r, 'shared/models/checker.json',
     json.dumps(net_good()).replace('0.6', '1e999'))), 'dev', r'^FAIL checker\.json: passLine is not of type number'),
    *((f'a version 3 checker with {what}', lambda r, c=change: (camera(r, []), net_file(r, c)), 'dev', r'^FAIL checker\.json: %s$' % problem)
      for what, change, problem in NET_FAULTS),
    ('a version 2 spread of 0', lambda r: (camera(r, []), checker_file(r, {'sign-a': {**V2, 'spread': [0] + [1] * 62}}, 2)),
     'dev', r'^FAIL checker\.json: signs\.sign-a\.spread\[0\] is 0, under 1e-06'),
    ('a version 2 depthWeight over 1', lambda r: (camera(r, []), checker_file(r, {'sign-a': {**V2, 'depthWeight': 2}}, 2)),
     'dev', r'^FAIL checker\.json: signs\.sign-a\.depthWeight is over 1'),
    ('a gap of 0',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]), checker_file(r, {'sign-a': {**OK, 'gap': 0}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-a\.gap is 0, not above 0'),
    ('a look-alike that is the sign itself',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]),
                checker_file(r, {'sign-a': {**OK, 'lookAlikes': ['sign-a']}})), 'dev',
     r'^FAIL sign-a: lists itself as a look-alike'),
    ('an unknown kind',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]), checker_file(r, {'sign-a': {**OK, 'kind': 'wave'}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-a\.kind is "wave", not one of hold, move'),
    ('a passed move sign with pathExamples and minMove',
     lambda r: (camera(r, [{'sign': 'sign-j', 'state': 'passed'}]), checker_file(r, {'sign-j': OK_MOVE})), 'dev', None),
    ('a move entry missing pathExamples',
     lambda r: (camera(r, [{'sign': 'sign-j', 'state': 'passed'}]),
                checker_file(r, {'sign-j': {k: v for k, v in OK_MOVE.items() if k != 'pathExamples'}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-j\.pathExamples is missing'),
    ('a hold entry with minMove',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]), checker_file(r, {'sign-a': {**OK, 'minMove': 0.1}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-a\.minMove is not allowed for kind hold'),
    # S3-06b review hardening cases
    ('a move entry with negative holdMs',
     lambda r: (camera(r, [{'sign': 'sign-j', 'state': 'passed'}]), checker_file(r, {'sign-j': {**OK_MOVE, 'holdMs': -1}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-j\.holdMs is -1, under 0'),
    ('a hold entry with holdMs 0',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]), checker_file(r, {'sign-a': {**OK, 'holdMs': 0}})), 'dev',
     r'^FAIL checker\.json: signs\.sign-a\.holdMs is 0, not above 0'),
    ('a checker entry with non-finite passLine',
     lambda r: (camera(r, [{'sign': 'sign-a', 'state': 'passed'}]),
                write_text(r, 'shared/models/checker.json',
                           json.dumps({'version': 1, 'signs': {'sign-a': {**OK, 'passLine': float('inf')}}}))), 'dev',
     r'^FAIL checker\.json: cannot be read as JSON'),
    # S3-31aw (F-241, F-270): web/camera-list.json switches signs on for dev and study websites; each needs a checker entry.
    ('a website list sign with its checker entry',
     lambda r: (camera(r, []), web_list(r, [{'sign': 'sign-a', 'state': 'draft'}]), checker_file(r, {'sign-a': OK})), 'dev',
     None),
    ('a website list sign with no checker entry',
     lambda r: (camera(r, []), web_list(r, [{'sign': 'sign-b', 'state': 'draft'}]), checker_file(r, {'sign-a': OK})), 'dev',
     r'^FAIL web/camera-list\.json: sign-b has no checker entry'),
    ('a website list sign with no file',
     lambda r: (camera(r, []), web_list(r, [{'sign': 'sign-zz', 'state': 'draft'}]), checker_file(r, {'sign-a': OK})), 'dev',
     r'^FAIL web/camera-list\.json: signs names sign-zz, which has no file'),
    # S3-31a (F-241, F-270): android/camera-list.json, the same for dev and study Android builds.
    ('an Android list sign with its checker entry',
     lambda r: (camera(r, []), android_list(r, [{'sign': 'sign-a', 'state': 'draft'}]), checker_file(r, {'sign-a': OK})), 'dev',
     None),
    ('an Android list sign with no checker entry',
     lambda r: (camera(r, []), android_list(r, [{'sign': 'sign-b', 'state': 'draft'}]), checker_file(r, {'sign-a': OK})), 'dev',
     r'^FAIL android/camera-list\.json: sign-b has no checker entry'),
    ('an Android list sign with no file',
     lambda r: (camera(r, []), android_list(r, [{'sign': 'sign-zz', 'state': 'draft'}]), checker_file(r, {'sign-a': OK})), 'dev',
     r'^FAIL android/camera-list\.json: signs names sign-zz, which has no file'),
]


def content_build(root, build):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(root / 'tools/content.py'), str(root / C), '--build', build],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def rule_apps(root, apps, sql=None):
    def change(d):
        for e in d['rules']:
            if e['id'] == 'best-merge':
                e['apps'] = apps
    edit_json(root, R + 'index.json', change)
    if sql is not None:
        (root / 'supabase/tests/zz_selftest.test.sql').write_text(sql, 'utf-8')


SERVER_RULES = [  # S4-05 (F-300): (what, how, args for tools/rules.py, FAIL regex or None for pass)
    ('a rule that lists supabase and a server test that names it',
     lambda r: rule_apps(r, ['web', 'android', 'supabase'], '-- rule:best-merge\n'),
     ['shared/rules', 'supabase/tests'], None),
    ('a rule that lists supabase and no server test names it',
     lambda r: rule_apps(r, ['web', 'android', 'supabase']),
     ['shared/rules', 'supabase/tests'],
     r'^FAIL index\.json: best-merge: apps lists supabase, and no file in supabase/tests names rule:best-merge$'),
    ('supabase listed twice',
     lambda r: rule_apps(r, ['supabase', 'supabase']),
     ['shared/rules', 'supabase/tests'],
     r'^FAIL index\.json: best-merge: apps is .*each once of web, android or supabase$'),
    ('a rule that lists supabase and no folder of server tests given',
     lambda r: rule_apps(r, ['web', 'android', 'supabase'], '-- rule:best-merge\n'),
     ['shared/rules'],
     r'^FAIL index\.json: best-merge: apps lists supabase, and no folder of server tests was given$'),
]


def rules_run(root, args):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(root / 'tools/rules.py'), *(str(root / a) for a in args)],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def signcheck_file(root, name, data):
    folder = root / R / 'signcheck'
    folder.mkdir(parents=True, exist_ok=True)
    (folder / name).write_text(json.dumps(data, indent=2) + '\n', 'utf-8')


def signcheck_good():
    return {
        'version': 1, 'rule': 'signcheck', 'about': 'A planted file', 'hands': 'owner',
        'examples': [{
            'name': 'a held A matches',
            'input': {
                'sign': 'sign-a',
                'checker': {
                    'kind': 'hold', 'passLine': 0.2, 'gap': 0.05, 'holdMs': 500, 'lookAlikes': [], 'examples': [[0.0]],
                },
                'frames': [{
                    't': 0, 'light': 0.5,
                    'hands': [{'side': 'right', 'points': [[0.5, 0.5, 0.0] for _ in range(21)]}],
                }],
            },
            'expect': {'answer': 'matched'},
        }],
    }


def signcheck_write(root, change=None, name='planted.json'):
    d = signcheck_good()
    if change:
        change(d)
    signcheck_file(root, name, d)


def net_cases(root, change=lambda d: None):
    """A planted file of version 3 cases (SC-SMARTER-2a): one checker for the whole file, and one example an op."""
    frames = signcheck_good()['examples'][0]['input']['frames']
    d = {'version': 1, 'rule': 'signcheck', 'about': 'A planted file', 'hands': 'synthetic', 'checker': net_good(), 'examples': [
        {'name': op, 'input': {'op': op, 'sign': 'sign-a', 'frames': frames}, 'expect': expect} for op, expect in (
            ('judge', {'answer': 'matched'}), ('frames', {'usable': [True], 'good': [True], 'passedAt': None}),
            ('features', {'features': [0.5] * 81}), ('scores', {'scores': [0.5, 0.5]}))]}
    change(d)
    (root / R / 'signcheck/v3').mkdir(parents=True, exist_ok=True)
    signcheck_file(root, 'v3/planted.json', d)


def signcheck_recording(root, claim='synthetic'):
    frames = signcheck_good()['examples'][0]['input']['frames']
    signcheck_file(root, 'planted.hands.json', {
        'version': 1, 'hands': claim, 'sign': 'sign-a', 'take': 1, 'fps': 15, 'frames': frames,
    })


def signcheck_missed(d):
    ex = d['examples'][0]
    other = signcheck_good()['examples'][0]['input']['checker']
    ex['input']['frames'] = []
    ex['input']['checker']['lookAlikes'] = ['sign-b']
    ex['input']['others'] = {'sign-b': other}
    ex['expect'] = {'answer': 'not-matched', 'hint': 'slower'}


def signcheck_frames(d, **expect):
    d['examples'][0]['input']['op'] = 'frames'
    d['examples'][0]['expect'] = {'usable': [True], 'good': [True], 'passedAt': None, **expect}


SIGNCHECK = [  # S3-06a (F-240, F-263, F-428): (what, how, FAIL regex or None for pass)
    ('an example file by the owner', lambda r: signcheck_write(r), None),
    ('a synthetic features example', lambda r: signcheck_write(r, lambda d: (
        d.update(hands='synthetic'), d['examples'][0]['input'].update(op='features'),
        d['examples'][0].update(expect={'features': [0.0, 0.1]}))), None),
    ('a file with no hands claim', lambda r: signcheck_write(r, lambda d: d.pop('hands')),
     r'^FAIL signcheck/planted\.json: hands is missing'),
    ('hands by someone else', lambda r: signcheck_write(r, lambda d: d.update(hands='someone')),
     r'^FAIL signcheck/planted\.json: hands is "someone", not owner or synthetic'),
    ('an example with no expect', lambda r: signcheck_write(r, lambda d: d['examples'][0].pop('expect')),
     r'^FAIL signcheck/planted\.json: a held A matches has no expect object'),
    ('an unknown reason', lambda r: signcheck_write(r, lambda d: d['examples'][0].update(
        expect={'answer': 'cant-see', 'reason': 'too-bright'})),
     r'^FAIL signcheck/planted\.json: a held A matches: reason "too-bright" is not one of no-hand, partly-out, too-dark, too-far'),
    ("a can't-see answer with no reason", lambda r: signcheck_write(r, lambda d: d['examples'][0].update(
        expect={'answer': 'cant-see'})),
     r'^FAIL signcheck/planted\.json: a held A matches: cant-see needs a reason'),
    ('a hand with 20 points', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['frames'][0]['hands'][0]['points'].pop()),
     r'^FAIL signcheck/planted\.json: a held A matches: frames\[0\]\.hands\[0\]\.points has 20 points, needs 21'),
    ('a recording that claims synthetic hands', signcheck_recording,
     r'^FAIL signcheck/planted\.hands\.json: a recording must say hands owner'),
    *((f'a recording that claims {claim} hands (RG-2)', lambda r, c=claim: signcheck_recording(r, c),
       r'^FAIL signcheck/planted\.hands\.json: a recording must say hands owner')
      for claim in ('volunteer', 'internet-temp', 'os2c-drive', 'os2c-kaggle')),
    ('a missed try with a hint, an empty run and a look-alike entry', lambda r: signcheck_write(r, signcheck_missed), None),
    ('a not-matched answer with no hint', lambda r: signcheck_write(r, lambda d: d['examples'][0].update(
        expect={'answer': 'not-matched'})),
     r'^FAIL signcheck/planted\.json: a held A matches: not-matched needs a hint'),
    ('an unknown hint', lambda r: signcheck_write(r, lambda d: d['examples'][0].update(
        expect={'answer': 'not-matched', 'hint': 'louder'})),
     r'^FAIL signcheck/planted\.json: a held A matches: hint "louder" is not one of light, distance, slower, move'),
    ('a hint on a matched answer', lambda r: signcheck_write(r, lambda d: d['examples'][0].update(
        expect={'answer': 'matched', 'hint': 'light'})),
     r'^FAIL signcheck/planted\.json: a held A matches: hint is only for not-matched'),
    ('a look-alike with no others entry', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(
        lookAlikes=['sign-b'])),
     r'^FAIL signcheck/planted\.json: a held A matches: others has no entry for look-alike sign-b'),
    ('an unnamed field in the checker', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(
        color=1)),
     r'^FAIL signcheck/planted\.json: a held A matches: checker\.color is not a field of a checker entry'),
    ('a move checker entry with pathExamples and minMove', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(
        kind='move', holdMs=0, minMove=0.12, pathExamples=[[[0.0, 0.0] for _ in range(16)]])), None),
    ('a hold checker entry with pathExamples', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(
        pathExamples=[[[0.0, 0.0] for _ in range(16)]])),
     r'^FAIL signcheck/planted\.json: a held A matches: checker\.pathExamples is only for kind move'),
    ('a move checker entry missing minMove or pathExamples', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(
        kind='move', holdMs=0)),
     r'^FAIL signcheck/planted\.json: a held A matches: checker\.minMove is required for kind move'),
    ('a move pathExample with 15 points instead of 16', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input']['checker'].update(
        kind='move', holdMs=0, minMove=0.12, pathExamples=[[[0.0, 0.0] for _ in range(15)]])),
     r'^FAIL signcheck/planted\.json: a held A matches: checker\.pathExamples\[0\] has 15 points, needs 16'),
    # LH-1 (F-452): op frames expects a usable and a good boolean per frame, and passedAt null or the t of a frame.
    ('a frames example', lambda r: signcheck_write(r, signcheck_frames), None),
    ('a frames example with one good too few', lambda r: signcheck_write(r, lambda d: signcheck_frames(d, good=[])),
     r'^FAIL signcheck/planted\.json: a held A matches: expect\.good must be a list of 1 booleans, one per frame$'),
    ('a frames example passing at a t no frame has', lambda r: signcheck_write(r, lambda d: signcheck_frames(d, passedAt=5)),
     r'^FAIL signcheck/planted\.json: a held A matches: expect\.passedAt must be null or the t of one of the frames$'),
    ('a frames example with an answer', lambda r: signcheck_write(r, lambda d: signcheck_frames(d, answer='matched')),
     r'^FAIL signcheck/planted\.json: a held A matches: expect\.answer is a field the shape does not name$'),
    # S3-06a review/security hardening cases
    ('a signcheck file containing null', lambda r: write_text(r, R + 'signcheck/planted.json', 'null\n'),
     r'^FAIL signcheck/planted\.json: is not an object'),
    ('a non-JSON file in signcheck/', lambda r: write_text(r, R + 'signcheck/planted.csv', 'a,b\n'),
     r'^FAIL signcheck/planted\.csv: only lowercase \.json files'),
    ('an uppercase .HANDS.json recording', lambda r: signcheck_file(r, 'planted.HANDS.json', {
        'version': 1, 'hands': 'synthetic', 'sign': 'sign-a', 'take': 1, 'fps': 15,
        'frames': signcheck_good()['examples'][0]['input']['frames']}),
     r'^FAIL signcheck/planted\.HANDS\.json: recording file name must end with lowercase \.hands\.json'),
    ('a file with duplicate hands keys', lambda r: write_text(
        r, R + 'signcheck/planted.json', '{"hands": "someone", ' + json.dumps(signcheck_good())[1:]),
     r'^FAIL signcheck/planted\.json: cannot be read as JSON: duplicate key "hands"'),
    ('a look-alike naming the sign itself', lambda r: signcheck_write(r, lambda d: (
        d['examples'][0]['input']['checker'].update(lookAlikes=['sign-a']),
        d['examples'][0]['input'].update(others={'sign-a': signcheck_good()['examples'][0]['input']['checker']}))),
     r'^FAIL signcheck/planted\.json: a held A matches: checker\.lookAlikes must not name sign-a itself'),
    ('an example name with a newline', lambda r: signcheck_write(r, lambda d: d['examples'][0].update(
        name='bad\nFAIL fake: spoof')),
     r'^FAIL signcheck/planted\.json: examples\[0\] has invalid name'),
    # SC-SMARTER-2a: signcheck/v3/ holds the cases of a version 3 checker, one checker a file
    ('version 3 cases', net_cases, None),
    *((f'version 3 cases whose checker has {what}', lambda r, c=change: net_cases(r, lambda d: c(d['checker'])),
       r'^FAIL signcheck/v3/planted\.json: checker\.%s$' % problem) for what, change, problem in NET_FAULTS),
    ('version 3 cases with a version 2 checker', lambda r: net_cases(r, lambda d: d.update(checker={'version': 2, 'signs': {}})),
     r'^FAIL signcheck/v3/planted\.json: checker is not a version 3 checker$'),
    ('version 3 cases with no checker', lambda r: net_cases(r, lambda d: d.pop('checker')),
     r'^FAIL signcheck/v3/planted\.json: checker is not a version 3 checker$'),
    ('version 3 cases of real hands', lambda r: net_cases(r, lambda d: d.update(hands='owner')),
     r'^FAIL signcheck/v3/planted\.json: hands is "owner", not synthetic$'),
    ('a recording among the version 3 cases', lambda r: ((r / R / 'signcheck/v3').mkdir(exist_ok=True), signcheck_file(
        r, 'v3/planted.hands.json', {})), r'^FAIL signcheck/v3/planted\.hands\.json: a recording is not allowed in v3/$'),
    ('a version 3 case of a sign its checker lacks', lambda r: net_cases(r, lambda d: d['examples'][0]['input'].update(sign='sign-c')),
     r'^FAIL signcheck/v3/planted\.json: judge: sign sign-c is not a letter of the checker$'),
    ('a version 3 case with its own checker', lambda r: net_cases(r, lambda d: d['examples'][0]['input'].update(checker=OK)),
     r'^FAIL signcheck/v3/planted\.json: judge: input\.checker is a field the shape does not name$'),
    ('a version 3 features case of 63 numbers', lambda r: net_cases(r, lambda d: d['examples'][2]['expect']['features'].__delitem__(slice(63, 81))),
     r'^FAIL signcheck/v3/planted\.json: features: expect\.features must be a list of 81 numbers$'),
    ('a version 3 scores case with a score too few', lambda r: net_cases(r, lambda d: d['examples'][3]['expect']['scores'].pop()),
     r'^FAIL signcheck/v3/planted\.json: scores: expect\.scores must be a list of 2 numbers from 0 to 1$'),
    ('a version 3 scores case of two frames', lambda r: net_cases(r, lambda d: d['examples'][3]['input'].update(
        frames=2 * d['examples'][3]['input']['frames'])),
     r'^FAIL signcheck/v3/planted\.json: scores: a scores case has one frame$'),
    ('a scores case of a version 2 checker', lambda r: signcheck_write(r, lambda d: d['examples'][0]['input'].update(op='scores')),
     r'^FAIL signcheck/planted\.json: a held A matches: op is "scores", not judge, features or frames$'),
    ('another folder in signcheck/', lambda r: (r / R / 'signcheck/v4').mkdir(),
     r'^FAIL signcheck/v4: sub-folder is not allowed in signcheck/$'),
]


def deps_allowed(web=(), android=(), pinned_web=(), pinned_android=(), functions=()):
    return json.dumps({
        'web': list(web),
        'android': list(android),
        'pinned': {'web': list(pinned_web), 'android': list(pinned_android)},
        'functions': list(functions),
    }, indent=2) + '\n'


DEPS_CASES = [  # S4-06 (F-385, F-397): (what, files, args for tools/deps.py, FAIL regex or None[, pass regex])
    ('a pinned web library with a ^ range',
     {'allowed.json': deps_allowed(web=['@supabase/supabase-js'], pinned_web=['@supabase/supabase-js']),
      'package.json': json.dumps({'devDependencies': {'@supabase/supabase-js': '^2.120.0'}})},
     ['package.json', 'allowed.json'],
     r'^FAIL @supabase/supabase-js is "\^2\.120\.0" in .*: a pinned library needs an exact version like 2\.120\.0$'),
    ('a pinned web library with an exact version',
     {'allowed.json': deps_allowed(web=['@supabase/supabase-js'], pinned_web=['@supabase/supabase-js']),
      'package.json': json.dumps({'devDependencies': {'@supabase/supabase-js': '2.120.0'}})},
     ['package.json', 'allowed.json'], None),
    ('a library that is not pinned keeps its ^ range',
     {'allowed.json': deps_allowed(web=['dexie'], pinned_web=['@supabase/supabase-js']),
      'package.json': json.dumps({'devDependencies': {'dexie': '^4.4.7'}})},
     ['package.json', 'allowed.json'], None),
    ('a pinned Android library whose version is 3.+',
     {'allowed.json': deps_allowed(android=['io.github.jan-tennert.supabase:bom'],
                                   pinned_android=['io.github.jan-tennert.supabase:bom']),
      'libs.versions.toml': '[versions]\nsupabase = "3.+"\n[libraries]\n'
                            'supabase-bom = { group = "io.github.jan-tennert.supabase", name = "bom", version.ref = "supabase" }\n'},
     ['libs.versions.toml', 'allowed.json'],
     r'^FAIL io\.github\.jan-tennert\.supabase:bom is "3\.\+" in .*: a pinned library needs an exact version'),
    ('a pinned Android library with an exact version',
     {'allowed.json': deps_allowed(android=['io.github.jan-tennert.supabase:bom'],
                                   pinned_android=['io.github.jan-tennert.supabase:bom']),
      'libs.versions.toml': '[versions]\nsupabase = "3.9.0"\n[libraries]\n'
                            'supabase-bom = { group = "io.github.jan-tennert.supabase", name = "bom", version.ref = "supabase" }\n'},
     ['libs.versions.toml', 'allowed.json'], None),
    ('an Edge function import that is not on the functions list',
     {'allowed.json': deps_allowed(functions=[]),
      'functions/delete-account/index.ts': 'import { createClient } from "npm:@supabase/supabase-js@2.120.0";\n',
      'functions/delete-account/deno.lock': '{}\n'},
     ['functions', 'allowed.json'],
     r'^FAIL .*functions/delete-account/index\.ts imports npm:@supabase/supabase-js@2\.120\.0, which is not on the functions list$'),
    ('an import on the list and no deno.lock',
     {'allowed.json': deps_allowed(functions=['npm:@supabase/supabase-js@2.120.0']),
      'functions/delete-account/index.ts': 'import { createClient } from "npm:@supabase/supabase-js@2.120.0";\n'},
     ['functions', 'allowed.json'],
     r'^FAIL .*functions/delete-account has imports and no deno\.lock$'),
    ('an npm: import with no exact version',
     {'allowed.json': deps_allowed(functions=['npm:@supabase/supabase-js']),
      'functions/delete-account/index.ts': 'import { createClient } from "npm:@supabase/supabase-js";\n',
      'functions/delete-account/deno.lock': '{}\n'},
     ['functions', 'allowed.json'],
     r'^FAIL .*imports npm:@supabase/supabase-js with no exact version$'),
    ('an Edge function with relative imports only',
     {'allowed.json': deps_allowed(functions=[]),
      'functions/delete-account/index.ts': 'import { x } from "./x.ts";\n'},
     ['functions', 'allowed.json'], None, r'0 imports'),
]


def deps_run(root, args):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(ROOT / 'tools/deps.py'), *(str(root / a) for a in args)],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


# Without git's own variables: a git hook sets them, and they would point these commands at the real repo.
NO_GIT = {k: v for k, v in os.environ.items() if not k.startswith('GIT_')}


def order_make(root, live):
    """Two commits of a small repo, the older one checked out, and a site whose commit.txt is live(older, newer)."""
    git = lambda *a: subprocess.run(['git', '-C', str(root), '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', *a],
                                    check=True, capture_output=True, text=True, env=NO_GIT).stdout.strip()
    (root / 'web/build').mkdir(parents=True)
    git('init', '-q')
    shas = []
    for name in ('older', 'newer'):
        git('commit', '-q', '--allow-empty', '--no-gpg-sign', '-m', name)
        shas.append(git('rev-parse', 'HEAD'))
    checkout, text = live(*shas)
    git('checkout', '-q', checkout)
    if text is not None:
        (root / 'commit.txt').write_text(text + '\n', 'utf-8')


def order_run(root):
    """Run the script of deploy.yml's step `order` as GitHub does (bash -e); curl reads the site from a file address."""
    text = (ROOT / '.github/workflows/deploy.yml').read_text('utf-8')
    script = re.search(r'        id: order\n(?:        .*\n)*?        run: \|\n((?:          .*\n)+)', text)[1]
    (root / 'order.sh').write_bytes(textwrap.dedent(script).encode('utf-8'))
    bash = 'bash'
    if os.name == 'nt':  # a plain bash can be the one of WSL
        out = subprocess.run(['git', '--exec-path'], check=True, capture_output=True, text=True).stdout.strip()
        bash = str(Path(out).parents[2] / 'bin/bash.exe')
    p = subprocess.run([bash, '-e', 'order.sh'], cwd=root, capture_output=True, text=True, encoding='utf-8', env={
        **NO_GIT, 'SITE': root.as_uri(), 'RUNNER_TEMP': root.as_posix(), 'GITHUB_OUTPUT': (root / 'output').as_posix()})
    deploys = (root / 'output').is_file() and (root / 'output').read_text('utf-8') == 'deploy=yes\n'
    marker = root / 'web/build/commit.txt'
    return p.returncode, '%s%s\nDEPLOYS %s %s\nRESULT %s' % (
        p.stdout, p.stderr, deploys, marker.read_text('utf-8').strip() if marker.is_file() else 'no marker',
        'FAIL' if p.returncode else 'PASS')


def contract_make(root, change, main=None):
    """A small repo whose origin/main holds shared/api, shared/text and the migrations. main(root), when given, is a later
    commit on origin/main that the branch does not have; change(root) is the branch's own work."""
    for part in ('shared/api', 'shared/text', 'supabase/migrations'):
        shutil.copytree(ROOT / part, root / part)
    git = lambda *a: subprocess.run(['git', '-C', str(root), '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', *a],
                                    check=True, capture_output=True, env=NO_GIT)
    git('init', '-q')
    for step in [lambda r: None] + ([main] if main else []):
        step(root)
        git('add', '.')
        git('commit', '-q', '--no-gpg-sign', '-m', 'main')
    git('update-ref', 'refs/remotes/origin/main', 'HEAD')
    if main:
        git('reset', '-q', '--hard', 'HEAD~1')
    change(root)


def contract_run(root, tool):
    args = {'api.py': ['shared/api', 'shared/text'], 'migrations.py': ['supabase/migrations']}[tool]
    p = subprocess.run([sys.executable, '-X', 'utf8', str(ROOT / 'tools' / tool), *(str(root / a) for a in args)],
                       capture_output=True, text=True, encoding='utf-8', env=NO_GIT)
    return p.returncode, p.stdout + p.stderr


def example(root, name, change):
    """Run change(examples) on the examples of shared/api/<name>."""
    edit_json(root, 'shared/api/' + name, lambda d: change(d['examples']))


MIG, NOTHING = 'supabase/migrations/', lambda r: None
ADDED = {'name': 'added', 'request': {'build': 1}, 'status': 200, 'reply': {'agreed': True}}
COMPARED = r'^INFO compared with origin/main'
GIT_CONTRACT_CASES = [  # S4-09: (tool, what, the branch's change, expect or None for a pass[, a later commit on origin/main])
    ('api.py', 'shared/api/ example modified against main', lambda r: example(r, 'me.json', lambda e: e[0]['reply'].pop('teacher')),
     r'^FAIL me\.json unagreed: reply\.teacher is on origin/main and gone here'),
    ('api.py', "a value's type changed against main", lambda r: example(r, 'me.json', lambda e: e[0]['request'].update(build='1')),
     r'^FAIL me\.json unagreed: request\.build was int on origin/main and is str here'),
    ('api.py', 'an example removed against main', lambda r: example(r, 'me.json', lambda e: e.pop(0)),
     r'^FAIL me\.json: the example "unagreed" is on origin/main and gone here'),
    ('api.py', 'an error code removed against main', lambda r: edit_json(r, 'shared/api/errors.json', lambda d: d['errors'].pop(0)),
     r'^FAIL errors\.json: the error "not_signed_in" is on origin/main and gone here'),
    ('api.py', 'shared/api/ new example added', lambda r: example(r, 'me.json', lambda e: e.append(ADDED)), None),
    ('api.py', 'an example added on main after the branch began', NOTHING, None, lambda r: example(r, 'me.json', lambda e: e.append(ADDED))),
    ('api.py', 'a UTC form that takes another time zone', lambda r: edit_json(r, 'shared/api/me.json', lambda d: d['dynamic'].update(
        {'$any:iso-utc': '^.+$'})), r'^FAIL me\.json: \$any:iso-utc'),
    ('migrations.py', 'applied migration edited on main', lambda r: append_text(r, next((r / MIG).glob('*.sql')), '-- edited\n'),
     r'^FAIL \d{14}_pilot_progress\.sql is on origin/main and was changed'),
    ('migrations.py', 'applied migration removed', lambda r: next((r / MIG).glob('*.sql')).unlink(),
     r'^FAIL \d{14}_pilot_progress\.sql is on origin/main and was changed'),
    ('migrations.py', 'new migration older than newest on main', lambda r: write_text(r, MIG + '20200101000000_old.sql', 'select 1;\n'),
     r'^FAIL 20200101000000_old\.sql is not newer than'),
    ('migrations.py', 'new migration older than one merged to main after the branch began',
     lambda r: write_text(r, MIG + '29990101000000_mine.sql', 'select 1;\n'), r'^FAIL 29990101000000_mine\.sql is not newer than',
     lambda r: write_text(r, MIG + '29990101000001_theirs.sql', 'select 1;\n')),
    ('migrations.py', 'two migrations with one timestamp', lambda r: [write_text(r, MIG + '29990101000000_%s.sql' % n, 'select 1;\n')
                                                                     for n in 'ab'], r'^FAIL 29990101000000_b\.sql has the timestamp of'),
    ('migrations.py', 'a migration with a bad name', lambda r: write_text(r, MIG + '2999_x.sql', 'select 1;\n'), r'^FAIL 2999_x\.sql'),
    ('migrations.py', 'a new migration, newest of all', lambda r: write_text(r, MIG + '29990101000000_new.sql', 'select 1;\n'), None),
    ('migrations.py', 'a migration merged to main after the branch began', NOTHING, None,
     lambda r: write_text(r, MIG + '29990101000000_theirs.sql', 'select 1;\n')),
]


GOES, STAYS = r'^DEPLOYS True [0-9a-f]{40}$', r'^DEPLOYS False no marker$'
ORDER_CASES = [  # deploy-order-fix: (what, live(older, newer) -> (this run's commit, the site's commit.txt), pass, must line)
    ('an older run after a newer one is skipped, says so and stays green', lambda o, n: (o, n), True,
     (STAYS, r'^::notice::Skipped, the site was not changed: it is already on the newer commit [0-9a-f]{40}, and')),
    ('a newer run after an older one deploys', lambda o, n: (n, o), True, (GOES,)),
    ('the same commit again deploys', lambda o, n: (n, n), True, (GOES,)),
    ('a site with no commit.txt answers with a page: deploys', lambda o, n: (o, '<!doctype html>'), True, (GOES,)),
    ('a commit that is not in the history is refused', lambda o, n: (o, 'a' * 40), False,
     r'^::error::The site is on commit a{40}, which is not in the history: nothing was changed\.\n(?:.*\n)*DEPLOYS False no marker$'),
    ('a site that cannot be read is refused', lambda o, n: (o, None), False, STAYS),
]


def tokens(root, old, new):
    css = root / 'shared/tokens/tokens.css'
    text = css.read_text('utf-8')
    assert text.count(old) == 1, old
    css.write_text(text.replace(old, new), 'utf-8')


def verify(root, env=None):
    # FSLQ_IN_SELFTEST: verify.py shared leaves out this self-test, which would otherwise run itself without end
    p = subprocess.run([sys.executable, '-X', 'utf8', str(root / 'tools/verify.py'), 'shared'], capture_output=True,
                       text=True, encoding='utf-8', env={**os.environ, 'FSLQ_IN_SELFTEST': '1', **(env or {})})
    return p.returncode, p.stdout + p.stderr


def copy(dest):
    for part in COPY:
        if (ROOT / part).is_file():
            (dest / part).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / part, dest / part)
        else:
            shutil.copytree(ROOT / part, dest / part, ignore=shutil.ignore_patterns('__pycache__', '.temp', '.branches'))


def planted(plant):
    """A case's folder: a copy of the repo's checked files, then its plant."""
    return lambda root: (copy(root), plant(root))


def said(expect):
    return 'RESULT PASS' if expect is None else '/%s/' % expect


def cases():
    """Every case in the order it prints: (its line, how to make its folder, how to check it, expect, must lines).
    expect None is a pass: RESULT PASS, no FAIL line and every must line; otherwise RESULT FAIL and a line like expect."""
    yield 'the real files give RESULT PASS and no FAIL line', copy, verify, None, ()
    for what, plant, expect, *env in PLANTS:
        yield ('planted %s: RESULT FAIL with a line like /%s/' % (what, expect), planted(plant),
               lambda r, env=env: verify(r, *env), expect, ())
    for what, plant, build, expect in BUILDS:
        yield ('content.py --build %s, %s: %s' % (build, what, said(expect)), planted(plant),
               lambda r, build=build: content_build(r, build), expect, ())
    for what, plant, args, expect in SERVER_RULES:
        yield ('rules.py with supabase in apps, %s: %s' % (what, said(expect)), planted(plant),
               lambda r, args=args: rules_run(r, args), expect, ())
    for what, plant, expect in SIGNCHECK:
        yield ('rules.py signcheck, %s: %s' % (what, said(expect)), planted(plant),
               lambda r: rules_run(r, ['shared/rules', 'supabase/tests']), expect, ())
    for what, files, args, expect, *must in DEPS_CASES:
        yield ('deps.py, %s: %s' % (what, said(expect)), lambda r, files=files: [write_text(r, *f) for f in files.items()],
               lambda r, args=args: deps_run(r, args), expect, must)
    for what, live, passes, must in ORDER_CASES:
        yield ("deploy.yml's order step, " + what, lambda r, live=live: order_make(r, live), order_run,
               None if passes else must, must if passes else ())
    for tool, what, change, expect, *main in GIT_CONTRACT_CASES:
        yield ('%s, %s: %s' % (tool, what, said(expect)), lambda r, change=change, main=main: contract_make(r, change, *main),
               lambda r, tool=tool: contract_run(r, tool), expect, (COMPARED,))


def run_case(root, case):
    line, make, check, expect, must = case
    make(root)
    code, out = check(root)
    if expect is None:
        ok = code == 0 and re.search(r'^RESULT PASS$', out, re.M) and not re.search(r'^FAIL', out, re.M) and all(
            re.search(m, out, re.M) for m in must)
    else:
        ok = code != 0 and re.search(r'^RESULT FAIL$', out, re.M) and re.search(expect, out, re.M)
    return bool(ok), line, out


def main():
    args = sys.argv[1:]
    if args and (len(args) != 2 or args[0] != '--filter'):
        sys.exit('usage: python -X utf8 tools/selftest/run.py [--filter <words in a case line>]')
    every = list(cases())
    chosen = [c for c in every if not args or args[1].lower() in c[0].lower()]
    # 4 cases at a time, each in its own folder (owner, 2026-12-08); map keeps the printed order.
    with tempfile.TemporaryDirectory() as tmp, ThreadPoolExecutor(4) as pool:
        results = list(pool.map(lambda ic: run_case(Path(tmp) / ('case%d' % ic[0]), ic[1]), enumerate(chosen)))
    for ok, line, out in results:
        if not ok:
            print(out)
    for ok, line, out in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    if args:
        print('INFO %d of %d cases ran (--filter %s)' % (len(chosen), len(every), args[1]))
        if not chosen:
            print('FAIL --filter %s matches no case' % args[1])
    ok = bool(chosen) and all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
