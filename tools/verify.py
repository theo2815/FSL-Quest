"""Run every machine check of one part of the code folder (UI build plan, § Checks a machine runs).
Usage: python -X utf8 tools/verify.py shared|web|android|supabase

Prints the FAIL lines of each check and one PASS or FAIL line per check, then RESULT PASS or RESULT FAIL.
The part supabase (S4-02) checks the pinned CLI, config, pgTAP database tests and secrets; it needs a running local stack and does not start one.
The part android (UB-07) runs the Gradle build and the unit tests; UB-08 adds the generated files (also in shared); UB-09 the walls; UB-10 the gallery checks. The part shared also checks rules.py against supabase/tests and traces server requirements (S4-05), and checks the API examples, the migrations and the generated server numbers (S4-09). The self-tests run as checks of their part (S2-31a):
tools/selftest/run.py, tools/heavy.py --selftest (the laptop lock) and tools/selftest/gallery.py --no-build (states.py and no_samples.py) in shared, tools/selftest/web.py (the website walls) and tools/selftest/e2e_report.py (a report merged from CI's machines) in web, tools/selftest/android.py (the Android walls) in android; the browser
checks prove themselves on every run (web/tests/gallery.spec.ts, the good and the bad fixture), and so do the Android ones
(android/app/src/test/kotlin/gallery/GallerySelfTest.kt).
"""
import hashlib, json, os, re, shutil, subprocess, sys, tempfile, tomllib
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOOLS, SHARED = ROOT / 'tools', ROOT / 'shared'


def script(name, *args):
    """Run tools/<name>; it passes when it exits 0 and prints RESULT PASS."""
    p = subprocess.run([sys.executable, '-X', 'utf8', str(TOOLS / name), *map(str, args)],
                       capture_output=True, text=True, encoding='utf-8')
    lines = (p.stdout + p.stderr).splitlines()
    ok = p.returncode == 0 and 'RESULT PASS' in lines
    shown = [l for l in lines if not l.startswith(('PASS', 'RESULT'))] if not ok else [l for l in lines if l.startswith('INFO')]
    return ok, shown


def allow_url():
    """The one hosted Supabase address a build of this run may hold (S4-07, F-324): none when built for the local stack."""
    url = os.environ.get('FSLQ_SUPABASE_URL', '')
    return ['--allow-url', url] if url.startswith('https://') else []


def text_examples():
    """shared/rules/text-examples.json agrees with the text files and with its own fill rule."""
    ex = json.loads((SHARED / 'rules/text-examples.json').read_text('utf-8'))
    text = {}
    for f in sorted((SHARED / 'text').glob('*.json')):
        text.update(json.loads(f.read_text('utf-8')))
    bad = []
    for x in ex['lookup']:
        got = text.get(x['key'], {}).get(x['lang'])
        if got != x['expect']:
            bad.append('lookup %s %s gives "%s", the example expects "%s": update the example' % (x['key'], x['lang'], got, x['expect']))
    for x in ex['fill']:
        got = re.sub(r'\{(\w+)\}', lambda m: str(x['slots'][m.group(1)]), x['line'])
        if got != x['expect']:
            bad.append('fill "%s" gives "%s", the example expects "%s"' % (x['line'], got, x['expect']))
    if not ex['lookup'] or not ex['fill']:
        bad.append('the examples need at least one lookup and one fill')
    return not bad, bad


def counts():
    """Not a check: the numbers a reader compares by eye (keys, icons, fonts and their SHA-256)."""
    files = sorted((SHARED / 'text').glob('*.json'))
    keys = sum(len(json.loads(f.read_text('utf-8'))) for f in files)
    fonts = sorted(SHARED.glob('fonts/*.ttf'))
    lines = ['INFO %d text keys in %d files, %d icons, %d fonts' % (keys, len(files), len(list(SHARED.glob('icons/*.svg'))), len(fonts))]
    lines += ['INFO %s sha256 %s' % (f.name, hashlib.sha256(f.read_bytes()).hexdigest()) for f in fonts]
    return True, lines


# S2-31b (F-072), S4-06 (F-309): the key and token files of the host, sign-in and signing never enter the repo.
SECRET_LINES = ('.dev.vars', '.wrangler/', 'client_secret*.json', '*service-account*.json', 'keystore.properties',
                '*.p12', '*.pem', 'google-services.json', 'supabase/.env', 'supabase/.temp/', 'supabase/.branches/')

# S4-06 (F-309, G-18, G-20): key shapes that must never appear in supabase/.
KEY_SHAPES = [
    (re.compile(r'sb_secret_[A-Za-z0-9_-]{20,}'), 'a Supabase secret key (sb_secret_)'),
    (re.compile(r'GOCSPX-[A-Za-z0-9_-]{20,}'), 'a Google client secret (GOCSPX-)'),
    (re.compile(r'eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{5,}'), 'a token that looks like a JWT'),
    (re.compile(r'-----BEGIN [A-Z ]*PRIVATE KEY-----'), 'a private key block'),
    (re.compile(r'''\bservice_role(?:_key)?\b\s*[=:]\s*["']?[A-Za-z0-9._-]{20,}''', re.I), 'a service_role value'),
]
TOML_SECRET_KEYS = ('secret', 'jwt_secret', 'password', 'client_secret', 'api_key', 'access_token',
                    'secret_key', 's3_secret_key', 'auth_token', 'pass')
TOML_SECRET_RE = re.compile(
    r'''^\s*(?:[\w.-]+\.)?['"]?(%s)['"]?\s*=\s*(?:"""(?!env\()[^"]+"""|''' % '|'.join(TOML_SECRET_KEYS)
    + r'''"(?!env\()[^"]+"|'(?!env\()[^']+')'''
)
TOML_ENV_RE = re.compile(r'^env\([^)]+\)$')


def _toml_secret_walk(obj, found):
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k in TOML_SECRET_KEYS and isinstance(v, str) and v and not TOML_ENV_RE.fullmatch(v):
                found.append(k)
            else:
                _toml_secret_walk(v, found)
    elif isinstance(obj, list):
        for item in obj:
            _toml_secret_walk(item, found)


def supabase_keys(root=ROOT):
    """S4-06 (F-309): scan supabase/ for secrets, logging only file, line and label (never matched text)."""
    bad = []
    base = root / 'supabase'
    if not base.is_dir():
        return False, ['FAIL supabase/: folder missing']
    for f in sorted(base.rglob('*')):
        if not f.is_file():
            continue
        rel = f.relative_to(base)
        if any(part in ('.temp', '.branches', 'node_modules') for part in rel.parts):
            continue
        if f.stat().st_size > 1024 * 1024:
            continue
        rel_str = rel.as_posix()
        raw = f.read_bytes()
        text = raw.decode('utf-16', errors='replace') if raw.startswith((b'\xff\xfe', b'\xfe\xff')) else raw.decode('utf-8', errors='replace')
        is_toml = f.suffix == '.toml'
        toml_line_hits = set()
        for lineno, line in enumerate(text.splitlines(), 1):
            for rx, label in KEY_SHAPES:
                if rx.search(line):
                    bad.append('FAIL supabase/%s:%d: %s' % (rel_str, lineno, label))
            if is_toml:
                m = TOML_SECRET_RE.match(line)
                if m:
                    toml_line_hits.add(m.group(1))
                    bad.append('FAIL supabase/%s:%d: a literal value for %s (use env(NAME))' % (rel_str, lineno, m.group(1)))
        if is_toml:
            try:
                parsed = tomllib.loads(text)
            except Exception:
                parsed = None
            if parsed is not None:
                found = []
                _toml_secret_walk(parsed, found)
                for key in found:
                    if key not in toml_line_hits:
                        bad.append('FAIL supabase/%s:1: a literal value for %s (use env(NAME))' % (rel_str, key))
    return not bad, bad


def ignored_secrets():
    """.gitignore holds each of SECRET_LINES as a whole line."""
    lines = {l.strip() for l in (ROOT / '.gitignore').read_text('utf-8').splitlines()}
    bad = ['FAIL .gitignore: no line %s' % s for s in SECRET_LINES if s not in lines]
    return not bad, bad


def shared():
    text = SHARED / 'text'
    return [
        ('counts', counts),
        ('textkeys', lambda: script('textkeys.py', text)),
        ('words', lambda: script('words.py', text)),
        ('noscore', lambda: script('noscore.py', text, 'SCR-01', 'SCR-99')),
        ('contrast', lambda: script('contrast.py', SHARED / 'tokens/tokens.css', SHARED / 'tokens/pairs.txt')),
        ('text-examples', text_examples),
        # S2-02: the content files and their shapes (shared/content); tools/selftest/run.py plants its mistakes.
        ('content', lambda: script('content.py', SHARED / 'content')),
        # S2-03: the rule files, their index and the numbers file (shared/rules); tools/selftest/run.py plants its mistakes.
        ('rules', lambda: script('rules.py', SHARED / 'rules', ROOT / 'supabase/tests')),
        # S3-17: the Python judge passes the same examples as the website's; a change under ml/ runs all three jobs (F-259)
        ('ml examples', lambda: script('../ml/test_examples.py')),
        # S4-05 (NFR-53): the server's tests are traced like the apps' tests
        ('requirements (server)', lambda: script('reqtrace.py', '--list', TOOLS / 'mvp-requirements.json',
                                                 '--sql', ROOT / 'supabase/tests', '--part', 'server')),
        # UB-08: the Android theme, icons and text keys are what tools/gen_android.py writes from shared/.
        ('generated', lambda: script('gen_android.py', '--check')),
        # S4-09: the contract with the server (shared/api), the migrations against main, and the server's copy of the
        # limits; tools/selftest/run.py and gen.py plant their mistakes.
        ('api examples', lambda: script('api.py', SHARED / 'api', SHARED / 'text')),
        ('migrations', lambda: script('migrations.py', ROOT / 'supabase/migrations')),
        ('generated server', lambda: script('gen_server.py', '--check')),
        # CH-11: Bao's approved art and use catalog (shared/animations/bao/); --selftest proves it.
        ('bao', lambda: script('bao_assets.py')),
        # IM-2: the island map art's sizes, no text or link in it, and its manifest; the self-test proves the check.
        # shortcut: with no map folder yet the art check only says so; IM-3 adds the folder, then it always runs.
        ('map', lambda: script('map_assets.py') if (SHARED / 'animations/map').is_dir()
            else (True, ['INFO map: no shared/animations/map/ yet (IM-3 adds it)'])),
        ('map self-test', lambda: script('map_assets.py', '--selftest')),
        # S2-31b: media only in shared/media/ and listed with size and hash, no file over 25 MiB, shared/ under budget;
        # the key files ignored. tools/selftest/run.py plants their mistakes.
        ('size', lambda: script('size.py')),
        ('supabase keys', supabase_keys),
        ('deps (functions)', lambda: script('deps.py', ROOT / 'supabase/functions', TOOLS / 'deps-allowed.json')),
        ('ignored secrets', ignored_secrets),
        # S2-33: the workflow rules (pinned actions, the deploy trigger, where the token may appear); run.py plants them.
        ('workflows', lambda: script('workflows.py', ROOT / '.github/workflows')),
        ('reqtrace self-test', lambda: script('selftest/reqtrace.py')),  # S2-31c: the NFR-53 trace's seven planted cases
        # S2-31a: the self-tests prove the checks above stop their planted mistakes. run.py runs this part on copies
        # of tools/ with FSLQ_IN_SELFTEST=1, so a copy leaves itself out instead of running without end. The laptop
        # lock (tools/heavy.py) proves itself here once, not in each of run.py's copies.
        *([] if os.environ.get('FSLQ_IN_SELFTEST') else [('self-test shared checks', lambda: script('selftest/run.py')),
                                                          ('self-test heavy-check lock', lambda: script('heavy.py', '--selftest'))]),
        ('self-test gallery scripts', lambda: script('selftest/gallery.py', '--no-build')),
    ]


def all_of(*results):
    return all(ok for ok, _ in results), [l for ok, lines in results if not ok for l in lines]


def npm(must_print, *args):
    """Run npm or npx in web/; it passes when it exits 0 and its output matches must_print."""
    tool = shutil.which(args[0] + '.cmd') or shutil.which(args[0])  # Windows has npm.cmd beside a shell script named npm
    p = subprocess.run([tool, *args[1:]], cwd=ROOT / 'web', capture_output=True, text=True, encoding='utf-8')
    # Colour codes off: GitHub's runner turns colours on, and they split the words must_print looks for.
    out = re.sub(r'\x1b\[[0-9;]*m', '', (p.stdout or '') + (p.stderr or ''))
    ok = p.returncode == 0 and re.search(must_print, out, re.M) is not None
    return ok, [] if ok else out.strip().splitlines()[-25:]


# The gallery checks of web/tests/gallery-checks.ts; each problem is an annotation named after its check.
GALLERY_CHECKS = ['accessibility', 'overflow', 'targets', 'status', 'skip', 'no-character', 'sound', 'motion']
_e2e = []


def report_tests(report):
    """The tests of a Playwright JSON report: a list of (project, title, passed, annotations, error text)."""
    found = []

    def walk(suite):
        for child in suite.get('suites', []):
            walk(child)
        for spec in suite.get('specs', []):
            for test in spec['tests']:
                results = test.get('results', [])
                # The report repeats a test's annotations on its result: keep each once.
                notes = list({(a['type'], a.get('description')): a for a in
                              test.get('annotations', []) + [a for r in results for a in r.get('annotations', [])]}.values())
                errors = re.sub(r'\x1b\[[0-9;]*m', '', '\n'.join(e.get('message', '') for r in results for e in r.get('errors', [])))
                found.append((test['projectName'], spec['title'], spec['ok'], notes, errors))
    for suite in report['suites']:
        walk(suite)
    return found


def e2e():
    """Run every browser test once (Playwright builds and serves both sites itself) and read its JSON report.
    On CI the tests ran on several machines and E2E_REPORT names their merged report (UB-11d): it is read instead."""
    if not _e2e:
        merged = os.environ.get('E2E_REPORT')
        if not merged:
            npm(r'', 'npx', 'playwright', 'test')
        _e2e.extend(report_tests(json.loads(Path(merged or ROOT / 'web/test-results/results.json').read_text('utf-8'))))
        if not _e2e:
            raise RuntimeError('Playwright ran no test')
    return _e2e


def listed_tests(*args, **env):
    """Every test Playwright would run, as (project, title): `--list` starts no server and runs nothing."""
    tool = shutil.which('npx.cmd') or shutil.which('npx')
    p = subprocess.run([tool, 'playwright', 'test', '--list', '--reporter=json', *args], cwd=ROOT / 'web', capture_output=True,
                       text=True, encoding='utf-8', env={**os.environ, 'PLAYWRIGHT_JSON_OUTPUT_FILE': '', **env})
    return [(t[0], t[1]) for t in report_tests(json.loads(p.stdout))]


def browser_tests():
    """Every listed test ran (a machine that never reported is not a pass) and every one passed."""
    ran = {(t[0], t[1]) for t in e2e()}
    bad = ['FAIL %s: never ran' % title for project, title in listed_tests() if (project, title) not in ran]
    # With the first lines of each error: a CI run keeps no report to open.
    bad += ['FAIL %s: %s' % (t[1], ' | '.join(t[4].splitlines()[:8])) for t in e2e() if not t[2]]
    return not bad, bad


def deployed_listed():
    """S2-34: with DEPLOY_URL set, the project deployed lists the seven tests of web/tests/deployed.spec.ts."""
    titles = [t for _, t in listed_tests('--project=deployed', DEPLOY_URL='https://example.invalid') if ' deployed: ' in t]
    return len(titles) == 7, [] if len(titles) == 7 else ['FAIL the project deployed lists %d of 7 tests' % len(titles)]


def e2e_titled(prefix):
    """Passes when tests whose title starts with prefix ran, and all passed."""
    tests = [t for t in e2e() if t[1].startswith(prefix)]
    bad = ['FAIL %s' % t[1] for t in tests if not t[2]]
    return bool(tests) and not bad, bad or ([] if tests else ['FAIL no test titled "%s..." ran' % prefix])


def e2e_containing(text):
    """Passes when tests whose title holds text ran, and all passed."""
    tests = [t for t in e2e() if text in t[1]]
    bad = ['FAIL %s' % t[1] for t in tests if not t[2]]
    return bool(tests) and not bad, bad or ([] if tests else ['FAIL no test titled "...%s..." ran' % text])


def build_kinds():
    """S2-16 (FR-21): an unknown FSLQ_BUILD word, and a normal build of content holding a draft sign, both stop the
    website build with their reason."""
    tool = shutil.which('npm.cmd') or shutil.which('npm')
    bad = []
    with tempfile.TemporaryDirectory() as tmp:
        content = Path(tmp) / 'content'
        shutil.copytree(SHARED / 'content', content)
        sign = content / 'signs/sign-a.json'
        sign.write_text(json.dumps({**json.loads(sign.read_text('utf-8')), 'draft': True}), 'utf-8')
        for env, must in [({'FSLQ_BUILD': 'oops'}, 'unknown build kind'),
                          ({'FSLQ_BUILD': 'normal', 'FSLQ_CONTENT_DIR': str(content)}, 'draft sign in a normal build')]:
            p = subprocess.run([tool, 'run', 'build'], cwd=ROOT / 'web', capture_output=True, text=True, encoding='utf-8',
                               env={**os.environ, **env})
            out = (p.stdout or '') + (p.stderr or '')
            if p.returncode == 0 or must not in out:
                bad.append('FAIL FSLQ_BUILD=%s: the build %s' % (
                    env['FSLQ_BUILD'], 'passed' if p.returncode == 0 else 'failed without "%s"' % must))
    return not bad, bad


TEST_PAGE_TEXT = ROOT / 'web/src/lib/features/signchecktest/text'


def test_page_finds(build):
    """What a built site holds of the Sign Check test page, and all there is to find: its built page, its mark, and each of
    its lines in three languages (the longest part between slots; one word, or a line the app also uses, proves nothing)."""
    shared = ''.join(f.read_text('utf-8') for d in ('text', 'content') for f in sorted((SHARED / d).rglob('*.json')))
    lines = {max(re.split(r'\{\w+\}', e[lang]), key=len).strip() for f in TEST_PAGE_TEXT.glob('*.json')
             for e in json.loads(f.read_text('utf-8')).values() for lang in ('en', 'fil', 'ceb')}
    want = {'the page sign-check-test.html', 'FSLQ-TEST-PAGE', *(l for l in lines if ' ' in l and l not in shared)}
    texts = [f.read_text('utf-8', errors='replace') for f in build.rglob('*') if f.suffix in ('.js', '.html', '.json', '.css')]
    found = {w for w in want if any(w in t for t in texts)}
    return found | ({'the page sign-check-test.html'} if (build / 'sign-check-test.html').is_file() else set()), want


def test_page_left_out():
    """sign-check-test-page (FR-21): a real normal build holds nothing of the test page. Our content is all draft, which stops
    a normal build, so for this one build the content check is answered with a pass; build_kinds proves that stop."""
    npm_tool = shutil.which('npm.cmd') or shutil.which('npm')
    with tempfile.TemporaryDirectory() as tmp:
        # Python reads sitecustomize before the script it was started with.
        (Path(tmp) / 'sitecustomize.py').write_text(
            "import os, sys\nif any(a.endswith('content.py') for a in sys.orig_argv):\n    os._exit(0)\n", 'utf-8')
        p = subprocess.run([npm_tool, 'run', 'build'], cwd=ROOT / 'web', capture_output=True, text=True, encoding='utf-8',
                           env={**os.environ, 'FSLQ_BUILD': 'normal',
                                'PYTHONPATH': os.pathsep.join(filter(None, [tmp, os.environ.get('PYTHONPATH')]))})
    if p.returncode != 0:
        return False, ['FAIL the normal build did not build'] + ((p.stdout or '') + (p.stderr or '')).strip().splitlines()[-15:]
    found, _ = test_page_finds(ROOT / 'web/build')
    bad = ['FAIL a normal build holds "%s" of the Sign Check test page' % f for f in sorted(found)]
    marks, lines = script('no_samples.py', ROOT / 'web/build', '--normal')
    shutil.rmtree(ROOT / 'web/build')  # a normal build of draft content is never left behind
    return marks and not bad, bad + ([] if marks else lines)


def test_page_in_dev():
    """The same look at the dev build finds every one of them, so a clean normal build is never a look at nothing."""
    found, want = test_page_finds(ROOT / 'web/build')
    bad = ['FAIL the dev build lacks "%s" of the Sign Check test page' % w for w in sorted(want - found)]
    return len(want) > 20 and not bad, bad or ([] if len(want) > 20 else ['FAIL only %d things to look for' % len(want)])


def gallery_entries():
    return [t for t in e2e() if t[0] == 'gallery' and re.search(r' \((en|fil|ceb)\)$', t[1])]


def gallery_check(check):
    """One gallery check over every entry in every language: FAIL lines from the problems it found."""
    entries = gallery_entries()
    bad = ['FAIL %s: %s' % (title, n.get('description')) for _, title, _, notes, _ in entries for n in notes if n['type'] == check]
    return bool(entries) and not bad, bad or ([] if entries else ['FAIL no gallery entry was checked'])


def languages():
    """Every entry was checked in English, Filipino and Cebuano, and passed in each."""
    runs = {}
    for _, title, ok, _, _ in gallery_entries():
        entry, lang = re.match(r'(.*) \((en|fil|ceb)\)$', title).groups()
        runs.setdefault(entry, {})[lang] = ok
    bad = ['FAIL %s: %s' % (e, ', '.join(l for l in ('en', 'fil', 'ceb') if not langs.get(l))) for e, langs in runs.items()
           if not all(langs.get(l) for l in ('en', 'fil', 'ceb'))]
    return bool(runs) and not bad, bad


def other_hosts():
    """No test saw a request to another host (each one is stopped before it leaves, then fails its test)."""
    bad = ['FAIL %s: %s' % (t[1], ' '.join(t[4].split('other hosts', 1)[1].split()[:40])) for t in e2e() if 'other hosts' in t[4]]
    return not bad, bad


_vitest = []


def unit():
    """Every website unit test passes; their names are kept for requirements_web (Playwright clears test-results/ later)."""
    ok, lines = npm(r'Tests\s+\d+ passed \(\d+\)$', 'npm', 'test', '--', '--reporter=default', '--reporter=json',
                    '--outputFile.json=test-results/vitest.json')
    if ok:  # a skipped or todo test proves nothing, so only the passed ones are kept
        report = json.loads((ROOT / 'web/test-results/vitest.json').read_text('utf-8'))
        _vitest[:] = [a['fullName'] for r in report['testResults'] for a in r['assertionResults'] if a['status'] == 'passed']
    return ok, lines


def requirements(part, names):
    """S2-31c (NFR-53): each MVP requirement of a finished phase in tools/mvp-requirements.json has a test of this part
    whose name holds its ID, a named person, or a note (tools/reqtrace.py)."""
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / 'names.txt'
        path.write_text('\n'.join(names) + '\n', 'utf-8')
        return script('reqtrace.py', '--list', TOOLS / 'mvp-requirements.json', '--names', path, '--part', part)


def requirements_web():
    return requirements('web', _vitest + [t[1] for t in e2e()])


def web():
    quick = [
        # The walls (UB-04); tools/selftest/web.py proves each one stops its planted mistake.
        ('deps', lambda: script('deps.py', ROOT / 'web/package.json', TOOLS / 'deps-allowed.json')),
        ('walls', lambda: npm(r'\A\s*\Z', 'npx', 'eslint', '.', '--max-warnings', '0')),  # ESLint prints nothing when clean
        ('rawtext', lambda: script('rawtext.py', ROOT / 'web/src')),
        ('build kinds', build_kinds),  # S2-16: before the real build, so build/ is the dev build
        ('test page not in a normal build', test_page_left_out),  # sign-check-test-page: also before the real build
        ('build', lambda: npm(r'Wrote site to "build"', 'npm', 'run', 'build')),
        ('test page in the dev build', test_page_in_dev),
        # Its words are outside shared/text, so that check never reads them.
        ('test page words', lambda: all_of(script('textkeys.py', TEST_PAGE_TEXT), script('words.py', TEST_PAGE_TEXT),
                                           script('noscore.py', TEST_PAGE_TEXT, 'SCR-01', 'SCR-99'))),
        # UB-05: the release build holds no sample and no gallery; how many drawn states have a sample.
        # S4-07: and no hosted Supabase address but this run's own.
        ('samples', lambda: script('no_samples.py', ROOT / 'web/build', *allow_url())),
        ('states', lambda: script('states.py', 'web')),
        # svelte-check prints the machine line only under Claude Code (CLAUDECODE=1), the human one everywhere else.
        ('types', lambda: npm(r'COMPLETED \d+ FILES 0 ERRORS|svelte-check found 0 errors', 'npm', 'run', 'check')),
        ('unit', unit),
        ('self-test website walls', lambda: script('selftest/web.py')),  # S2-31a
        # S2-29b: the install manifest and its icons; the self-test plants a missing icon, a wrong size, no maskable icon.
        ('manifest', lambda: script('manifest.py', ROOT / 'web/static')),
        ('manifest self-test', lambda: script('manifest.py', '--selftest')),
        ('deployed spec lists', deployed_listed),  # S2-34: the live site's tests, which the deploy workflow runs
    ]
    # E2E_REPORT=off: the quick checks only. A worker while working, CI's web-quick job beside the browser machines, and
    # CI on main after a merge, whose pull request ran the browser tests on the same code (owner, 2026-12-08).
    if os.environ.get('E2E_REPORT') == 'off':
        print('INFO browser tests left out (E2E_REPORT=off): CI runs them on every pull request')
        return quick
    # E2E_ONLY=1: CI's job web, after web-quick ran the quick checks. unit runs again for the names requirements reads.
    if os.environ.get('E2E_ONLY') == '1':
        print('INFO quick checks left out (E2E_ONLY=1): the job web-quick ran them')
        return [('unit', unit)] + web_browser()
    return quick + web_browser()


def web_browser():
    """The checks that read the browser tests' report (e2e above), then the requirements trace and the report self-test."""
    return [
        # The browser tests run once (e2e above); each line below reads its part of the report.
        ('offline open', lambda: e2e_titled('offline open')),
        ('address', lambda: e2e_titled('address:')),  # S2-09
        # S2-10b: Lesson 1 played as a guest in the built app, and S2's security line: a guest run sends nothing.
        ('lesson 1', lambda: e2e_titled('lesson1:')),
        ('guest run', lambda: e2e_titled('guest run:')),
        ('other hosts', other_hosts),
        ('build kind tests', lambda: e2e_containing(' build: ')),  # S2-16: the preview line and noindex
        ('csp', lambda: e2e_containing(' csp: ')),  # S2-32: the content security policy
        *[(check, lambda check=check: gallery_check(check)) for check in GALLERY_CHECKS],
        ('languages', languages),
        ('gallery self-test', lambda: e2e_titled('self-test:')),
        # CH-11B: Bao's art offline, his first cues once, still under reduced motion, and hidden. CH-11F and CH-11D:
        # his lesson moments and crossing (bao-lesson.spec.ts) and his catalog uses elsewhere (bao-screens.spec.ts).
        ('bao', lambda: e2e_titled('bao:')),
        # UB-64: each flow of the vault's flows notes tapped through in the gallery, with the tap counts they promise.
        ('flows', lambda: e2e_titled('flows:')),
        # S2-29b: install and offline in the built app; each SR-16 action marked "No" offline; NFR-46 with our server down.
        ('install', lambda: e2e_titled('install:')),
        ('sr16 table', lambda: e2e_titled('sr16:')),
        ('nfr46', lambda: e2e_titled('nfr46:')),
        ('browser tests', browser_tests),
        ('requirements', requirements_web),  # S2-31c (NFR-53): after the tests whose names it reads
        # UB-11d: how a report merged from CI's machines is read; a machine that never reported is a FAIL.
        ('report self-test', lambda: script('selftest/e2e_report.py')),
    ]


def gradle(*tasks):
    """Run the Gradle wrapper in android/; it passes when it exits 0 and prints BUILD SUCCESSFUL."""
    wrapper = ROOT / 'android' / ('gradlew.bat' if sys.platform == 'win32' else 'gradlew')
    p = subprocess.run([str(wrapper), '--console=plain', *tasks], cwd=ROOT / 'android',
                       capture_output=True, text=True, encoding='utf-8', errors='replace')
    out = (p.stdout or '') + (p.stderr or '')
    ok = p.returncode == 0 and re.search(r'^BUILD SUCCESSFUL', out, re.M) is not None
    shown = [l for l in out.splitlines() if l.startswith('e: ') or l.endswith(' FAILED') or 'Error' in l]
    return ok, [] if ok else (shown or out.strip().splitlines())[-25:]


_junit = []


def junit():
    """Every module's unit tests as the last `gradlew test` reported them: a list of (test name, passed, failure text)."""
    if not _junit:
        for f in sorted((ROOT / 'android').glob('*/build/test-results/*/TEST-*.xml')):
            for case in ET.parse(f).getroot().iter('testcase'):
                if case.find('skipped') is not None:  # a skipped test did not run: it neither passes nor proves a requirement
                    continue
                bad = case.find('failure') if case.find('failure') is not None else case.find('error')
                _junit.append((case.get('name'), bad is None, '' if bad is None else (bad.text or bad.get('message') or '')))
    return _junit


def junit_named(prefix):
    """Passes when tests whose name starts with prefix ran, and all passed."""
    tests = [t for t in junit() if t[0].startswith(prefix)]
    bad = ['FAIL %s' % t[0] for t in tests if not t[1]]
    return bool(tests) and not bad, bad or ([] if tests else ['FAIL no test named "%s..." ran' % prefix])


def android_entries():
    """(entry, language, passed, failure text) of GalleryChecksTest, whose tests are named checks[<entry> (<lang>)]."""
    return [(*re.match(r'checks\[(.*) \((en|fil|ceb)\)\]$', n).groups(), ok, text) for n, ok, text in junit()
            if re.match(r'checks\[.* \((en|fil|ceb)\)\]$', n)]


def android_check(check):
    """One gallery check over every entry in every language: its lines of the failure text, `<check>: <problem>`."""
    entries = android_entries()
    bad = ['FAIL %s (%s): %s' % (e, lang, m.group(1)) for e, lang, _, text in entries
           for m in re.finditer(r'(?:^|AssertionError: )%s: (.*)$' % re.escape(check), text, re.M)]
    return bool(entries) and not bad, bad or ([] if entries else ['FAIL no gallery entry was checked'])


def android_languages():
    runs = {}
    for entry, lang, ok, _ in android_entries():
        runs.setdefault(entry, {})[lang] = ok
    bad = ['FAIL %s: %s' % (e, ', '.join(l for l in ('en', 'fil', 'ceb') if not langs.get(l))) for e, langs in runs.items()
           if not all(langs.get(l) for l in ('en', 'fil', 'ceb'))]
    return bool(runs) and not bad, bad


def android_samples(android=ROOT / 'android'):
    """S2-17: every release file of every build kind holds no sample and no gallery; none found is a FAIL."""
    apks = sorted(android.glob('app/build/outputs/apk/*/release/*-release-unsigned.apk'))
    if not apks:
        return False, ['FAIL no release APK under app/build/outputs/apk/*/release/: build one first (gradlew :app:assembleDevRelease)']
    # A normal APK also must hold no draft sign file and no test-only login mark (no_samples.py --normal, S2-16).
    runs = [script('no_samples.py', apk, *(['--normal'] if apk.parent.parent.name == 'normal' else []), *allow_url()) for apk in apks]
    return all(ok for ok, _ in runs), [line for _, lines in runs for line in lines]


# The gallery checks of android/app/src/test/kotlin/gallery/Checks.kt (CHECKS there); sound is a wall (android_walls.py).
ANDROID_GALLERY_CHECKS = ['accessibility', 'overflow', 'targets', 'status', 'skip', 'no-character', 'motion']


def android():
    return [
        # UB-07: the six modules build (a module that uses one it may not see does not compile), and every unit test passes.
        # S2-17: the dev build of each type, and the study and normal manifests so the walls read all four (the normal
        # APK itself refuses today's draft content: checkNormalContent). ci-study-build: the study build's own Kotlin
        # (app/src/study/) is compiled too; no other build holds it, so nothing else here would see a mistake in it.
        ('build', lambda: gradle(':app:assembleDevDebug', ':app:assembleDevRelease', ':app:processStudyDebugManifest',
                                 ':app:compileStudyDebugKotlin', ':app:processNormalReleaseManifest')),
        # UB-09: the walls Gradle does not hold (after the build: it reads the merged manifests);
        # tools/selftest/android.py proves each one stops its planted mistake.
        ('deps', lambda: script('deps.py', ROOT / 'android/gradle/libs.versions.toml', TOOLS / 'deps-allowed.json')),
        ('walls', lambda: script('android_walls.py', ROOT / 'android')),
        ('rawtext', lambda: script('rawtext.py', ROOT / 'android/app/src')),
        # UB-10: the release file holds no sample and no gallery; how many drawn states have a sample.
        ('samples', android_samples),
        ('states', lambda: script('states.py', 'android')),
        # Every unit test, the gallery's included (Robolectric); each line below reads its part of the report.
        ('unit', lambda: gradle('test')),
        *[(check, lambda check=check: android_check(check)) for check in ANDROID_GALLERY_CHECKS],
        ('languages', android_languages),
        ('gallery self-test', lambda: junit_named('self-test')),
        ('gallery lists every file', lambda: junit_named('the gallery lists')),
        # UB-65: each flow of the flows notes, tapped through in the gallery (FlowsTest), with its tap count.
        ('flows', lambda: junit_named('flows[')),
        ('requirements', lambda: requirements('android', [t[0] for t in junit()])),  # S2-31c (NFR-53)
        # S2-30: FR-125's offline label and the public rows of the SR-16 table with the network off (Sr16Test).
        ('offline (SR-16)', lambda: junit_named('sr16 ')),
        ('generated', lambda: script('gen_android.py', '--check')),
        ('generator self-test', lambda: script('selftest/gen.py')),
        ('self-test android walls', lambda: script('selftest/android.py')),  # S2-31a
    ]


def supabase_cli_pinned(root=ROOT, cli_version=None):
    """S4-02: supabase --version equals CLI: in supabase/AGENTS.md, which equals version: of supabase/setup-cli in checks.yml."""
    agents = (root / 'supabase/AGENTS.md').read_text('utf-8')
    m_agents = re.search(r'(?m)^CLI:\s*(\S+)\s*$', agents)
    wf = (root / '.github/workflows/checks.yml').read_text('utf-8')
    m_step = re.search(r'(?m)^[ \t]*-\s+uses:\s*supabase/setup-cli@[0-9a-f]{40}\b.*(?:\n(?:[ \t]+(?!-\s).*|$))*', wf)
    m_ci = re.search(r'(?m)^[ \t]+version:\s*[\'"]?([^\s\'"]+)', m_step.group(0)) if m_step else None
    bad = []
    agents_ver = m_agents.group(1) if m_agents else None
    ci_ver = m_ci.group(1) if m_ci else None
    if not agents_ver:
        bad.append('FAIL supabase/AGENTS.md: missing CLI: <number> line')
    elif agents_ver.startswith('v'):
        bad.append('FAIL supabase/AGENTS.md: CLI pin must be a bare number without v, got %s' % agents_ver)
    if not ci_ver:
        bad.append('FAIL .github/workflows/checks.yml: missing pinned supabase/setup-cli version:')
    elif ci_ver.startswith('v'):
        bad.append('FAIL .github/workflows/checks.yml: supabase/setup-cli version must be a bare number without v, got %s' % ci_ver)
    if cli_version is None:
        tool = shutil.which('supabase.exe') or shutil.which('supabase')
        if not tool:
            bad.append('FAIL supabase CLI not found on PATH')
        else:
            p = subprocess.run([tool, '--version'], capture_output=True, text=True, encoding='utf-8')
            lines = [l.strip() for l in (p.stdout or '').splitlines() if l.strip()]
            cli_version = lines[0] if p.returncode == 0 and lines else None
            if not cli_version:
                bad.append('FAIL supabase --version failed (exit %d)' % p.returncode)
    if agents_ver and ci_ver and agents_ver != ci_ver:
        bad.append('FAIL CLI pin mismatch: supabase/AGENTS.md has %s, checks.yml has %s' % (agents_ver, ci_ver))
    if cli_version and agents_ver and cli_version != agents_ver:
        bad.append('FAIL installed supabase --version is %s, expected %s' % (cli_version, agents_ver))
    return not bad, bad


def supabase_config(root=ROOT):
    """S4-02: supabase/config.toml holds project_id fsl-quest and keeps anonymous, confirmations and local Google off."""
    cfg = tomllib.loads((root / 'supabase/config.toml').read_text('utf-8'))
    bad = []
    if cfg.get('project_id') != 'fsl-quest':
        bad.append('FAIL supabase/config.toml: project_id is %r, expected "fsl-quest"' % (cfg.get('project_id'),))
    auth = cfg.get('auth') or {}
    checks = [
        ('auth.enable_anonymous_sign_ins', auth.get('enable_anonymous_sign_ins')),
        ('auth.email.enable_confirmations', (auth.get('email') or {}).get('enable_confirmations')),
        ('auth.external.google.enabled', ((auth.get('external') or {}).get('google') or {}).get('enabled')),
    ]
    for key, val in checks:
        if val is not False:
            bad.append('FAIL supabase/config.toml: %s is %r, expected false' % (key, val))
    return not bad, bad


def supabase_db_tests(root=ROOT):
    """S4-02: supabase test db exits 0, prints Result: PASS, and runs every *.test.sql file."""
    files = sorted((root / 'supabase/tests').glob('*.test.sql'))
    if not files:
        return False, ['FAIL supabase/tests: no *.test.sql files found']
    tool = shutil.which('supabase.exe') or shutil.which('supabase')
    if not tool:
        return False, ['FAIL supabase CLI not found on PATH']
    p = subprocess.run([tool, 'test', 'db'], cwd=root, capture_output=True, text=True, encoding='utf-8')
    out = re.sub(r'\x1b\[[0-9;]*m', '', (p.stdout or '') + (p.stderr or ''))
    m_files = re.search(r'\bFiles=(\d+)\b', out)
    ran = int(m_files.group(1)) if m_files else None
    passed = p.returncode == 0 and re.search(r'^Result: PASS$', out, re.M) is not None and ran == len(files)
    if passed:
        return True, []
    bad = out.strip().splitlines()[-25:]
    if ran != len(files):
        bad.append('FAIL supabase test db: ran Files=%s, expected %d' % (ran, len(files)))
    return False, bad


def supabase():
    return [
        ('cli pinned', supabase_cli_pinned),
        ('config', supabase_config),
        ('database tests', supabase_db_tests),
        ('no secret', supabase_keys),
        ('self-test supabase checks', lambda: script('selftest/supabase.py')),
    ]


PARTS = {'shared': shared, 'web': web, 'android': android, 'supabase': supabase}


def main():
    if len(sys.argv) != 2 or sys.argv[1] not in PARTS:
        sys.exit(__doc__)
    all_ok = True
    for name, check in PARTS[sys.argv[1]]():
        try:
            ok, lines = check()
        except Exception as e:  # a check that crashes is a failed check, never a pass
            ok, lines = False, ['%s crashed: %r' % (name, e)]
        for line in lines:
            print(line if line.startswith(('FAIL', 'INFO')) else 'FAIL ' + line)
        print(('PASS ' if ok else 'FAIL ') + name)
        all_ok &= ok
    print('RESULT ' + ('PASS' if all_ok else 'FAIL'))
    sys.exit(0 if all_ok else 1)


if __name__ == '__main__':
    main()
