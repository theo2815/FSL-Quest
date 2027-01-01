"""Self-test of the website walls (UB-04). Usage: python -X utf8 tools/selftest/web.py

Each wall must stop its planted mistake and let the allowed code through:
- ESLint (web/eslint.config.js): the parts' imports, network calls, raw HTML elements, sound. ESLint's type-aware
  parser only reads files that exist, so each plant is written into web/src as __plant__NN.*, linted in one run,
  and deleted again; a leftover from a killed run is deleted at the start. Plants are never committed.
- tools/rawtext.py (typed words, colour values, palette tokens) and tools/deps.py (libraries) run on temporary copies.
- The guest watch of the browser tests (NFR-20) runs once on a page that sends a request to another address.
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import json, os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WEB = ROOT / 'web'

# (what is planted, where in web/, its content, the lines ESLint must report for it: [] means none at all)
IMP, SYN, GLB, PRP, EL = ('no-restricted-imports', 'no-restricted-syntax', 'no-restricted-globals',
                          'no-restricted-properties', 'svelte/no-restricted-html-elements')
DATA = "import { t } from '#lib/data/text.svelte.ts';\nexport const x = t('brand');\n"
ELEMENTS = ['button', 'a', 'dialog', 'select', 'input', 'textarea', 'table', 'progress', 'details', 'video', 'canvas', 'audio']
LINT = [
    # A part imports only what code-structure.md § 3 allows.
    ('core uses data (.ts)', 'src/lib/core', 'ts', DATA, [IMP]),
    ('data re-exports ui (.ts)', 'src/lib/data', 'ts', "export { default as Icon } from '#lib/ui/Icon.svelte';\n", [IMP]),
    ('ui uses data (.svelte)', 'src/lib/ui', 'svelte',
     "<script lang=\"ts\">\n\timport { t } from '#lib/data/text.svelte.ts';\n</script>\n\n<p>{t('brand')}</p>\n", [IMP]),
    ('ui reaches data through ../ (.ts)', 'src/lib/ui', 'ts', DATA.replace('#lib/data/', '../data/'), [IMP]),
    ('ui hides ../ after #lib (.ts)', 'src/lib/ui', 'ts', DATA.replace('#lib/data/', '#lib/ui/../data/'), [IMP]),
    ('remote uses ui (.ts)', 'src/lib/remote', 'ts', "export { default as Icon } from '#lib/ui/Icon.svelte';\n", [IMP]),
    ('signcheck uses data (.ts)', 'src/lib/signcheck', 'ts', DATA, [IMP]),
    ('signcheck uses remote (.ts)', 'src/lib/signcheck', 'ts', "import '#lib/remote/client.ts';\n", [IMP]),
    ('a feature uses another feature (.svelte)', 'src/lib/features/home', 'svelte',
     "<script lang=\"ts\">\n\timport Learn from '#lib/features/session/Learn.svelte';\n</script>\n\n<Learn />\n", [IMP]),
    ('a feature uses another feature through ../ (.ts)', 'src/lib/features/home', 'ts',
     "import '../session/learn.ts';\n", [IMP]),
    ('a feature imports another feature on demand (.ts)', 'src/lib/features/home', 'ts',
     "export const open = () => import('#lib/features/session/learn.ts');\n", [SYN]),
    # fetch, XMLHttpRequest, WebSocket, EventSource and sendBeacon only in remote and the service worker.
    ('fetch in a feature (.svelte)', 'src/lib/features/home', 'svelte',
     "<script lang=\"ts\">\n\tvoid fetch('/x');\n</script>\n", [GLB + '.*fetch']),
    ('window.fetch in a feature (.ts)', 'src/lib/features/home', 'ts', "void window.fetch('/x');\n", [GLB + '.*fetch']),
    ('globalThis.fetch in a route (.svelte)', 'src/routes', 'svelte',
     "<script lang=\"ts\">\n\tvoid globalThis.fetch('/x');\n</script>\n", [GLB + '.*fetch']),
    ('XMLHttpRequest in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const r = new XMLHttpRequest();\n",
     [GLB + '.*XMLHttpRequest']),
    ('WebSocket in data (.ts)', 'src/lib/data', 'ts', "export const s = new WebSocket('ws://localhost');\n",
     [GLB + '.*WebSocket']),
    ('EventSource in ui (.svelte)', 'src/lib/ui', 'svelte',
     "<script lang=\"ts\">\n\tconst e = new EventSource('/x');\n\te.close();\n</script>\n", [GLB + '.*EventSource']),
    ('sendBeacon in a feature (.ts)', 'src/lib/features/home', 'ts', "navigator.sendBeacon('/x');\n", [PRP + '.*sendBeacon']),
    # core never reads the clock or makes a random number: both are handed in.
    ('Date.now in core (.ts)', 'src/lib/core', 'ts', "export const x = Date.now();\n", [GLB + '.*Date']),
    ('new Date in core (.ts)', 'src/lib/core', 'ts', "export const x = new Date();\n", [GLB + '.*Date']),
    ('Math.random in core (.ts)', 'src/lib/core', 'ts', "export const x = Math.random();\n", [PRP + '.*Math.random']),
    ('crypto.randomUUID in core (.ts)', 'src/lib/core', 'ts', "export const x = crypto.randomUUID();\n", [GLB + '.*crypto']),
    ('performance.now in core (.ts)', 'src/lib/core', 'ts', "export const x = performance.now();\n", [GLB + '.*performance']),
    # In features/ and routes/: no raw element that ui owns, and no sound.
    ('raw elements in a feature (.svelte)', 'src/lib/features/home', 'svelte',
     ''.join('<%s></%s>\n' % (e, e) if e != 'input' else '<input />\n' for e in ELEMENTS),
     [EL + '.*<%s>' % e for e in ELEMENTS]),
    ('a raw button in a route (.svelte)', 'src/routes', 'svelte', '<button>{1}</button>\n', [EL + '.*<button>']),
    ('a raw button in the gallery (.svelte)', 'src/routes/gallery', 'svelte', '<button>{1}</button>\n', [EL + '.*<button>']),
    ('a sound in a feature (.ts)', 'src/lib/features/home', 'ts', "void new Audio('/x.mp3').play();\n", [GLB + '.*Audio']),
    ('raw video and canvas in a feature (.svelte)', 'src/lib/features/home', 'svelte',
     '<video></video>\n<canvas></canvas>\n', [EL + '.*<video>', EL + '.*<canvas>']),
    # signcheck: no way out of the page, no capture APIs, no non-relative dynamic import, and fetch only in load.ts (S3-07b).
    ('importScripts in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const w = () => importScripts('x.js');\n",
     [GLB + ".*'importScripts'"]),
    ('Worker in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const w = new Worker('/x.js');\n",
     [GLB + ".*'Worker'"]),
    ('SharedWorker in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const w = new SharedWorker('/x.js');\n",
     [GLB + ".*'SharedWorker'"]),
    ('RTCPeerConnection in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const p = new RTCPeerConnection();\n",
     [GLB + ".*'RTCPeerConnection'"]),
    ('WebTransport in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const t = new WebTransport('https://x.invalid');\n",
     [GLB + ".*'WebTransport'"]),
    ('MediaRecorder in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const r = new MediaRecorder(new MediaStream());\n",
     [GLB + ".*'MediaRecorder'"]),
    ('ImageCapture in signcheck (.ts)', 'src/lib/signcheck', 'ts', "export const c = new ImageCapture(new MediaStreamTrack());\n",
     [GLB + ".*'ImageCapture'"]),
    ('dynamic import of a URL in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const d = () => import('https://cdn.example/x.js');\n", [SYN]),
    ('dynamic import of a variable in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const d = (u: string) => import(u);\n", [SYN]),
    ('fetch in another signcheck file', 'src/lib/signcheck', 'ts',
     "export const f = () => fetch('/models/x.json');\n", [GLB + '.*fetch']),
    ('window.fetch in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const f = () => window.fetch('/models/x.json');\n", [GLB + ".*'fetch'"]),
    ('frames.fetch in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const f = () => frames.fetch('/models/x.json');\n", [GLB + ".*'fetch'"]),
    ('sendBeacon in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const s = () => navigator.sendBeacon('/x');\n", [PRP + '.*sendBeacon']),
    # Only signcheck/camera.ts opens the camera (S3-15d, FR-54); no code captures the screen.
    ('getUserMedia in another signcheck file (.ts)', 'src/lib/signcheck', 'ts',
     "export const c = () => navigator.mediaDevices.getUserMedia({ video: true });\n", [PRP + '.*getUserMedia']),
    ('getUserMedia in a feature (.ts)', 'src/lib/features/home', 'ts',
     "export const c = () => navigator.mediaDevices.getUserMedia({ video: true });\n", [PRP + '.*getUserMedia']),
    ('getUserMedia in core (.ts)', 'src/lib/core', 'ts',
     "export const c = () => navigator.mediaDevices.getUserMedia({ video: true });\n", [PRP + '.*getUserMedia']),
    ('getUserMedia in remote (.ts)', 'src/lib/remote', 'ts',
     "export const c = () => navigator.mediaDevices.getUserMedia({ video: true });\n", [PRP + '.*getUserMedia']),
    ('getDisplayMedia in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const c = () => navigator.mediaDevices.getDisplayMedia();\n", [PRP + '.*getDisplayMedia']),
    ('Vite ?worker import in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "import W from './worker.ts?worker';\nexport const w = W;\n", [SYN]),
    ('Vite ?sharedworker dynamic import in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const w = () => import('./worker.ts?sharedworker');\n", [SYN]),
    ('destructuring globalThis in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "const { fetch: f } = globalThis;\nexport const x = f;\n", [SYN]),
    ('chained globalThis.window in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const f = () => globalThis.window.fetch('/x');\n", [SYN]),
    ('computed globalThis access in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const f = (globalThis as Record<string, unknown>)['fe' + 'tch'];\n", [SYN]),
    ('Reflect.get in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const f = Reflect.get(globalThis, 'fetch');\n", [GLB + ".*'Reflect'"]),
    ('WebSocketStream in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const s = new WebSocketStream('wss://x.invalid');\n", [GLB + ".*'WebSocketStream'"]),
    ('window.open in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const o = () => window.open('https://x.invalid');\n", [GLB + ".*'open'"]),
    ('location.assign in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const go = () => location.assign('https://x.invalid');\n", [PRP + '.*assign']),
    ('location.href assignment in signcheck (.ts)', 'src/lib/signcheck', 'ts',
     "export const go = () => { location.href = 'https://x.invalid'; };\n", [SYN]),
    ('inline eslint-disable cannot bypass signcheck wall (.ts)', 'src/lib/signcheck', 'ts',
     "// eslint-disable-next-line no-restricted-globals\nexport const p = new RTCPeerConnection();\n",
     [GLB + ".*'RTCPeerConnection'"]),
    # Study-only wall: recorder and test mode may not be imported by normal routes or other parts (S3-07c, F-252, F-281).
    ('a normal route imports the recorder (.ts)', 'src/routes/home', 'ts',
     "import '#lib/features/recorder/recorder.ts';\n", [IMP]),
    ('a normal route imports test mode through ../ (.ts)', 'src/routes/home', 'ts',
     "import '../../lib/features/accuracytest/tally.ts';\n", [IMP]),
    ('a normal route imports extensionless data/accuracy (.ts)', 'src/routes/home', 'ts',
     "import '#lib/data/accuracy';\n", [IMP]),
    ('a normal route imports recorder on demand (.ts)', 'src/routes/home', 'ts',
     "export const r = () => import('#lib/features/Recorder/recorder.ts');\n", [SYN]),
    ('a normal route uses non-literal dynamic import (.ts)', 'src/routes/home', 'ts',
     "export const r = (p: string) => import(p);\n", [SYN]),
    ('data imports sibling ./accuracy.ts (.ts)', 'src/lib/data', 'ts',
     "import './accuracy.ts';\n", [IMP]),
    ('a feature imports study file via root dynamic import (.ts)', 'src/lib/features/home', 'ts',
     "export const r = () => import('/src/lib/data/accuracy.ts');\n", [SYN]),
    ('a top-level file in features imports recorder (.ts)', 'src/lib/features', 'ts',
     "import '#lib/features/recorder/recorder.ts';\n", [IMP]),
    # Only src/lib/remote/client.ts may import @supabase/* (S4-03, F-303, G-06).
    # The harness names every planted file __plant__NN.<ext>, so the allowed client.ts cannot be planted;
    # the real src/lib/remote/client.ts linting clean in the walls check is that proof.
    ('supabase-js in a feature (.ts)', 'src/lib/features/home', 'ts', "import { createClient } from '@supabase/supabase-js';\nexport const c = createClient;\n", [IMP]),
    ('supabase-js in data (.ts)', 'src/lib/data', 'ts', "import { createClient } from '@supabase/supabase-js';\nexport const c = createClient;\n", [IMP]),
    ('supabase-js in ui (.ts)', 'src/lib/ui', 'ts', "import { createClient } from '@supabase/supabase-js';\nexport const c = createClient;\n", [IMP]),
    ('supabase-js in a route (.svelte)', 'src/routes', 'svelte',
     "<script lang=\"ts\">\n\timport { createClient } from '@supabase/supabase-js';\n\tvoid createClient;\n</script>\n", [IMP]),
    ('supabase-js in another remote file (.ts)', 'src/lib/remote', 'ts', "import { createClient } from '@supabase/supabase-js';\nexport const c = createClient;\n", [IMP]),
    ('supabase-js imported on demand in a feature (.ts)', 'src/lib/features/home', 'ts', "export const load = () => import('@supabase/supabase-js');\n", [SYN]),
    # Allowed, so these must pass: the walls must not block the parts' normal work.
    ('the gallery may link with a plain <a> (.svelte)', 'src/routes/gallery', 'svelte',
     '<a href="https://svelte.dev/docs/kit">{1}</a>\n', []),
    ('remote may fetch (.ts)', 'src/lib/remote', 'ts', "export const get = (u: string) => fetch(u);\n", []),
    ('core may use a clock handed in (.ts)', 'src/lib/core', 'ts', "export const f = (now: () => string) => now();\n", []),
    ('data may import its own folder (.ts)', 'src/lib/data', 'ts',
     "import { LANGS } from './text.svelte.ts';\nexport const n = LANGS.length;\n", []),
    ('ui may use ui and shared (.svelte)', 'src/lib/ui', 'svelte',
     "<script lang=\"ts\">\n\timport Icon from '#lib/ui/Icon.svelte';\n</script>\n\n<Icon name=\"star\" />\n", []),
    ('a feature may use data and ui (.svelte)', 'src/lib/features/home', 'svelte',
     "<script lang=\"ts\">\n\timport { t } from '#lib/data/text.svelte.ts';\n\timport Icon from '#lib/ui/Icon.svelte';\n"
     "</script>\n\n<Icon name=\"star\" />\n<p>{t('brand')}</p>\n", []),
    ('a feature may draw a snippet the caller passes', 'src/lib/features/home', 'svelte',
     "<script lang=\"ts\">\n\timport type { Snippet } from 'svelte';\n\tlet { picture }: { picture: Snippet } = $props();\n"
     "</script>\n\n{@render picture()}\n", []),
    ('signcheck may read self.location.origin and pass self to a guard (.ts)', 'src/lib/signcheck', 'ts',
     "const g = (s: Record<string, unknown>, o: string) => [s, o];\n"
     "export const x = g(self as unknown as Record<string, unknown>, self.location.origin);\n", []),
]

# (what is planted, file under src/, content, the FAIL line rawtext.py must print; None: it must pass)
RAW = [
    ('words in a feature\'s markup', 'lib/features/home/Home.svelte', '<p>Welcome back</p>\n',
     r'^FAIL lib/features/home/Home\.svelte:1 words typed.*Welcome back'),
    ('words in a text attribute', 'lib/features/home/Home.svelte',
     '<script lang="ts">\n\timport Icon from \'#lib/ui/Icon.svelte\';\n</script>\n\n<Icon name="x" aria-label="Close" />\n',
     r'^FAIL lib/features/home/Home\.svelte:5 words typed.*Close'),
    ('words in a route', 'routes/+page.svelte', '<h1>{1}</h1>\n<p>\n\tHello\n</p>\n',
     r'^FAIL routes/\+page\.svelte:3 words typed.*Hello'),
    ('a hex colour in a feature\'s style', 'lib/features/home/Home.svelte',
     '<p>{1}</p>\n\n<style>\n\tp {\n\t\tcolor: #c0392b;\n\t}\n</style>\n',
     r'^FAIL lib/features/home/Home\.svelte:5 colour value.*#c0392b'),
    ('an rgb() colour in a feature (.ts)', 'lib/features/home/home.ts', "export const c = 'rgb(255 0 0)';\n",
     r'^FAIL lib/features/home/home\.ts:1 colour value.*rgb\('),
    ('a named colour in a route\'s style', 'routes/+layout.svelte', '<style>\n\tp { background: white; }\n</style>\n',
     r'^FAIL routes/\+layout\.svelte:2 colour value.*white'),
    ('a palette token in a feature', 'lib/features/home/Home.svelte',
     '<p>{1}</p>\n\n<style>\n\tp {\n\t\tcolor: var(--p-sand);\n\t}\n</style>\n',
     r'^FAIL lib/features/home/Home\.svelte:5 palette token.*--p-sand'),
    ('a palette token in a feature (.ts)', 'lib/features/home/home.ts', "export const c = 'var(--p-sea)';\n",
     r'^FAIL lib/features/home/home\.ts:1 palette token.*--p-sea'),
    ('allowed: words in a gallery page','routes/gallery/+page.svelte',
     '<h1>All pieces</h1>\n', None),
    ('allowed: text keys, blocks, entities, role tokens', 'lib/features/home/Home.svelte',
     '<script lang="ts">\n\t// See issue #123; https://example.org/a\n\timport { t } from \'#lib/data/text.svelte.ts\';\n'
     '\tlet { items, n }: { items: string[]; n: number } = $props();\n</script>\n\n'
     '{#each items as item (item)}\n\t<p aria-label={t(\'brand\')} title="{t(\'brand\')}">{t(item, { n })}&nbsp;·</p>\n{/each}\n'
     '{#if n > 1}<span class="tag wide">{n}</span>{:else}<span>{\'}\'}</span>{/if}\n<!-- Note: plain words -->\n\n'
     '<style>\n\t/* #fff white */\n\tp { color: var(--c-text); background: transparent; }\n</style>\n', None),
]


def eslint_plants():
    for old in (WEB / 'src').rglob('__plant__*'):
        old.unlink()  # a leftover of a killed run
    files = []
    try:
        for i, (_, folder, ext, content, _) in enumerate(LINT):
            f = WEB / folder / ('__plant__%02d.%s' % (i, ext))
            f.write_text(content, 'utf-8')
            files.append(f)
        npx = shutil.which('npx.cmd') or shutil.which('npx')
        p = subprocess.run([npx, 'eslint', '--format', 'json', *[str(f.relative_to(WEB)) for f in files]],
                           cwd=WEB, capture_output=True, text=True, encoding='utf-8')
    finally:
        for f in files:
            f.unlink(missing_ok=True)
    try:
        report = {Path(r['filePath']).name: r['messages'] for r in json.loads(p.stdout)}
    except ValueError:
        print(p.stdout + p.stderr)
        return [(False, 'ESLint ran and gave a JSON report')]
    results = []
    for i, (what, folder, ext, _, expect) in enumerate(LINT):
        msgs = report.get('__plant__%02d.%s' % (i, ext), [])
        got_all = ['%s %s' % (m.get('ruleId'), m['message']) for m in msgs]
        got_err = ['%s %s' % (m.get('ruleId'), m['message']) for m in msgs if m.get('severity') == 2]
        if expect:
            ok = all(any(re.search(e, g) for g in got_err) for e in expect)
            line = 'planted %s: ESLint reports %s' % (what, ', '.join('/%s/' % e for e in expect))
        else:
            ok = not got_all
            line = 'allowed %s: ESLint reports nothing' % what
        if not ok:
            print('  %s gave: %s' % (what, got_all))
        results.append((ok, line))
    return results


def run(tool, *args):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(ROOT / 'tools' / tool), *map(str, args)],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def passed(code, out):
    return code == 0 and re.search(r'^RESULT PASS$', out, re.M) and not re.search(r'^FAIL', out, re.M)


def failed(code, out, expect):
    return code != 0 and re.search(r'^RESULT FAIL$', out, re.M) and re.search(expect, out, re.M)


def rawtext_plants(tmp):
    results = []
    for i, (what, path, content, expect) in enumerate(RAW):
        src = tmp / ('raw%d' % i)
        (src / path).parent.mkdir(parents=True)
        (src / path).write_text(content, 'utf-8')
        code, out = run('rawtext.py', src)
        ok = passed(code, out) if expect is None else failed(code, out, expect)
        results.append((ok, '%s: rawtext.py %s' % (what, 'passes' if expect is None else 'prints /%s/' % expect)))
        if not ok:
            print(out)
    return results


def deps_plants(tmp):
    pkg = json.loads((WEB / 'package.json').read_text('utf-8'))
    allowed = ROOT / 'tools/deps-allowed.json'
    results = []
    for what, section, name in [('a library nobody allowed', 'devDependencies', 'left-pad'),
                                ('a network library', 'dependencies', 'axios')]:
        bad = json.loads(json.dumps(pkg))
        bad.setdefault(section, {})[name] = '^1.0.0'
        f = tmp / ('package-%s.json' % name)
        f.write_text(json.dumps(bad), 'utf-8')
        code, out = run('deps.py', f, allowed)
        expect = r'^FAIL %s .*not in' % name
        ok = failed(code, out, expect)
        results.append((ok, 'planted %s: deps.py prints /%s/' % (what, expect)))
        if not ok:
            print(out)
    code, out = run('deps.py', WEB / 'package.json', allowed)
    results.append((passed(code, out), 'the real web/package.json passes deps.py'))
    return results


# S2-35a: the watch every guest run uses (web/tests/gallery-checks.ts, NFR-20) must list a request to another address.
# The page is answered by the route, so no server and no port is needed; the plant's HTML comes in PLANT_HTML.
GUEST_SPEC = """import { expect, test } from '@playwright/test';
import { blockOtherHosts } from './gallery-checks.ts';

test('the guest watch', async ({ page, context }) => {
	const own = 'http://localhost:4173';
	const otherHosts = await blockOtherHosts(context, own);
	await page.route(own + '/', (r) => r.fulfill({ contentType: 'text/html', body: process.env.PLANT_HTML }));
	await page.goto(own + '/');
	await page.waitForLoadState('networkidle');
	expect(otherHosts, 'requests to another address').toEqual([]);
});
"""


def guest_plants(tmp):
    spec, config = WEB / 'tests' / '__plant__guest.spec.ts', WEB / '__plant__.config.ts'
    config.write_text("import { defineConfig } from '@playwright/test';\nexport default defineConfig({ testDir: 'tests', "
                      "testMatch: '__plant__*.spec.ts', reporter: 'line', outputDir: %s, use: { channel: 'chrome' } });\n"
                      % json.dumps(str(tmp / 'pw')), 'utf-8')
    spec.write_text(GUEST_SPEC, 'utf-8')
    npx = shutil.which('npx.cmd') or shutil.which('npx')
    results = []
    try:
        for what, html, bad in [('planted a guest request to another address', '<img src="https://example.invalid/p.gif">', True),
                                ('allowed a guest request to our own address', '<img src="/p.gif">', False)]:
            p = subprocess.run([npx, 'playwright', 'test', '--config', config.name], cwd=WEB, capture_output=True, text=True,
                               encoding='utf-8', env={**os.environ, 'PLANT_HTML': html})
            out = p.stdout + p.stderr
            ok = (p.returncode != 0 and 'example.invalid' in out) if bad else p.returncode == 0
            results.append((ok, '%s: the guest watch %s' % (what, 'lists it' if bad else 'lists nothing')))
            if not ok:
                print(out)
    finally:
        spec.unlink(missing_ok=True)
        config.unlink(missing_ok=True)
    return results


# S3-12c (F-278): the watch of a camera step (web/tests/gallery-checks.ts, FR-42) must list a request to our own
# address that sends something (a body, a method other than GET or HEAD, a query), and a WebSocket. Built like the
# guest plants above.
OWN_SPEC = """import { expect, test } from '@playwright/test';
import { watchOwnBodies } from './gallery-checks.ts';

test('the own-address watch', async ({ page, context }) => {
	const own = 'http://localhost:4173';
	const sent = await watchOwnBodies(context, own);
	await page.route(own + '/', (r) => r.fulfill({ contentType: 'text/html', body: process.env.PLANT_HTML }));
	await page.goto(own + '/');
	await page.waitForLoadState('networkidle');
	expect(sent, 'requests to our own address that send something').toEqual([]);
});
"""


def own_plants(tmp):
    spec, config = WEB / 'tests' / '__plant__own.spec.ts', WEB / '__plant__.config.ts'
    config.write_text("import { defineConfig } from '@playwright/test';\nexport default defineConfig({ testDir: 'tests', "
                      "testMatch: '__plant__*.spec.ts', reporter: 'line', outputDir: %s, use: { channel: 'chrome' } });\n"
                      % json.dumps(str(tmp / 'pw-own')), 'utf-8')
    spec.write_text(OWN_SPEC, 'utf-8')
    npx = shutil.which('npx.cmd') or shutil.which('npx')
    results = []
    try:
        for what, html, expect in [
                ('planted a POST with a body to our own address', "<script>fetch('/p',{method:'POST',body:'x'})</script>", 'POST http://localhost:4173/p'),
                ('allowed a GET to our own address', '<img src="/p.gif">', None),
                ('planted a GET with data in its address', '<img src="/p.gif?d=x">', 'GET http://localhost:4173/p.gif?d=x'),
                ('planted a WebSocket', "<script>new WebSocket('ws://localhost:4173/x')</script>", 'websocket ws://localhost:4173/x')]:
            p = subprocess.run([npx, 'playwright', 'test', '--config', config.name], cwd=WEB, capture_output=True, text=True,
                               encoding='utf-8', env={**os.environ, 'PLANT_HTML': html})
            out = p.stdout + p.stderr
            ok = p.returncode == 0 if expect is None else (p.returncode != 0 and expect in out)
            results.append((ok, '%s: the own-address watch %s' % (what, 'lists nothing' if expect is None else 'lists %s' % expect)))
            if not ok:
                print(out)
    finally:
        spec.unlink(missing_ok=True)
        config.unlink(missing_ok=True)
    return results


def testlogin_marks(build: Path) -> list[str]:
    if not build.is_dir():
        return []
    hits = []
    for f in sorted(build.rglob('*')):
        if f.is_file() and b'FSLQ-TESTLOGIN' in f.read_bytes():
            hits.append(f.relative_to(build).as_posix())
    return hits


def build_mark_plants(tmp: Path):
    build = WEB / 'build'
    files = [f for f in build.rglob('*') if f.is_file()] if build.is_dir() else []
    if not files:
        return [
            (False, 'the website build without FSLQ_TESTLOGIN holds no FSLQ-TESTLOGIN (web/build is missing or empty)'),
            (False, 'planted: a copy of the build with the mark in one file is caught (web/build is missing or empty)'),
            (False, 'planted: a copy of the build with a disallowed Supabase address is caught (web/build is missing or empty)')
        ]
    hits = testlogin_marks(build)
    clean_ok = len(hits) == 0
    if not clean_ok:
        print('  unexpected FSLQ-TESTLOGIN mark in:', hits)
    copy = tmp / 'build-copy'
    shutil.copytree(build, copy)
    js_files = sorted(copy.rglob('*.js'))
    if not js_files:
        return [
            (clean_ok, 'the website build without FSLQ_TESTLOGIN holds no FSLQ-TESTLOGIN'),
            (False, 'planted: a copy of the build with the mark in one file is caught (no .js file in build)'),
            (False, 'planted: a copy of the build with a disallowed Supabase address is caught (no .js file in build)')
        ]
    target = js_files[0]
    target.write_bytes(target.read_bytes() + b'\n/* FSLQ-TESTLOGIN */\n')
    rel = target.relative_to(copy).as_posix()
    planted_hits = testlogin_marks(copy)
    planted_ok = rel in planted_hits
    if not planted_ok:
        print('  expected mark in %s, got: %s' % (rel, planted_hits))
    target.write_bytes(target.read_bytes() + b'\nconst u="https://wrongprojectabcdefgh.supabase.co";\n')  # S4-07 (F-324)
    code, out = run('no_samples.py', copy)
    url_ok = failed(code, out, r'^FAIL .*disallowed Supabase address https://wrongprojectabcdefgh\.supabase\.co$')
    if not url_ok:
        print(out)
    return [
        (clean_ok, 'the website build without FSLQ_TESTLOGIN holds no FSLQ-TESTLOGIN'),
        (planted_ok, 'planted: a copy of the build with the mark in one file is caught'),
        (url_ok, 'planted: a copy of the build with a disallowed Supabase address is caught')
    ]


# S3-07a: the _headers policy reader (web/tests/headers-policy.ts, NFR-20, FR-42) must catch bad directives and pass real _headers.
HEADERS_SPEC = """import { expect, test } from '@playwright/test';
import { problems } from './headers-policy.ts';

test('the headers policy rules', () => {
	expect(problems(process.env.PLANT_HEADERS ?? '')).toEqual([]);
});
"""


def headers_plants(tmp):
    spec, config = WEB / 'tests' / '__plant__headers.spec.ts', WEB / '__plant__.config.ts'
    config.write_text("import { defineConfig } from '@playwright/test';\nexport default defineConfig({ testDir: 'tests', "
                      "testMatch: '__plant__*.spec.ts', reporter: 'line', outputDir: %s });\n"
                      % json.dumps(str(tmp / 'pw-headers')), 'utf-8')
    spec.write_text(HEADERS_SPEC, 'utf-8')
    real = (WEB / 'static' / '_headers').read_text('utf-8')
    bad_inline, n1 = re.subn(r"(script-src\b[^;\r\n]*)", r"\1 'unsafe-inline'", real, count=1)
    bad_host, n2 = re.subn(r"(script-src\b[^;\r\n]*)", r"\1 https://example.com", real, count=1)
    bad_wasm, n3 = re.subn(r"(^/\*\r?\n\s+Content-Security-Policy:[^\r\n]*)", r"\1; script-src 'self' 'wasm-unsafe-eval'",
                           real, count=1, flags=re.M)
    cases = [
        ("planted 'unsafe-inline' in the worker block's script-src", bad_inline, 'unsafe-inline', n1 == 1),
        ("planted https://example.com in the worker block's script-src", bad_host, 'example.com', n2 == 1),
        ("planted 'wasm-unsafe-eval' in the /* block's directives", bad_wasm, 'wasm-unsafe-eval', n3 == 1),
        ('allowed: the real web/static/_headers', real, None, True),
    ]
    npx = shutil.which('npx.cmd') or shutil.which('npx')
    results = []
    try:
        for what, text, expect, mutated in cases:
            if not mutated:
                results.append((False, '%s: could not build plant from web/static/_headers' % what))
                continue
            p = subprocess.run([npx, 'playwright', 'test', '--config', config.name], cwd=WEB, capture_output=True, text=True,
                               encoding='utf-8', env={**os.environ, 'PLANT_HEADERS': text})
            out = p.stdout + p.stderr
            ok = (p.returncode != 0 and expect in out) if expect else p.returncode == 0
            results.append((ok, '%s: problems() %s' % (what, ('prints %s' % expect) if expect else 'passes')))
            if not ok:
                print(out)
    finally:
        spec.unlink(missing_ok=True)
        config.unlink(missing_ok=True)
    return results


def _eslint_config(npx, rel_path: str):
    p = subprocess.run([npx, 'eslint', '--print-config', rel_path],
                       cwd=WEB, capture_output=True, text=True, encoding='utf-8')
    if p.returncode != 0:
        target = WEB / rel_path
        if not target.exists():
            created_dirs = []
            cur = target.parent
            while not cur.exists() and cur != WEB:
                created_dirs.append(cur)
                cur = cur.parent
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text('', 'utf-8')
            try:
                p = subprocess.run([npx, 'eslint', '--print-config', rel_path],
                                   cwd=WEB, capture_output=True, text=True, encoding='utf-8')
            finally:
                target.unlink(missing_ok=True)
                for d in created_dirs:
                    if d.is_dir() and not any(d.iterdir()):
                        d.rmdir()
    if p.returncode != 0:
        return None, p.stdout + p.stderr
    try:
        return json.loads(p.stdout), ''
    except ValueError:
        return None, p.stdout + p.stderr


SIGNCHECK_ALL_GLOBALS = {
    'fetch', 'XMLHttpRequest', 'WebSocket', 'EventSource', 'importScripts', 'Worker', 'SharedWorker',
    'RTCPeerConnection', 'WebTransport', 'WebSocketStream', 'MediaRecorder', 'ImageCapture', 'open', 'Reflect',
}
STUDY_ONLY_REGEX = r'(^|/)(features/(accuracytest|recorder)(?:/|$|[?#])|data/accuracy(?:\.ts)?(?:$|[?#]))'


def config_plants():
    npx = shutil.which('npx.cmd') or shutil.which('npx')
    cases = [
        ('src/lib/signcheck/load.ts', SIGNCHECK_ALL_GLOBALS - {'fetch', 'Worker'}, {'fetch', 'Worker'},
         'eslint config for src/lib/signcheck/load.ts lacks fetch and Worker and holds all other signcheck walls'),
        ('src/lib/signcheck/eyes.ts', SIGNCHECK_ALL_GLOBALS, set(),
         'eslint config for src/lib/signcheck/eyes.ts holds all signcheck walls including fetch and Worker'),
        ('src/lib/signcheck/guard.ts', SIGNCHECK_ALL_GLOBALS, set(),
         'eslint config for src/lib/signcheck/guard.ts holds all signcheck walls including fetch and Worker'),
        ('src/lib/signcheck/guard-install.ts', SIGNCHECK_ALL_GLOBALS, set(),
         'eslint config for src/lib/signcheck/guard-install.ts holds all signcheck walls including fetch and Worker'),
    ]
    results = []
    for rel, must_have, must_lack, label in cases:
        cfg, err = _eslint_config(npx, rel)
        if cfg is None:
            print(err)
            results.append((False, label))
            continue
        rules = cfg.get('rules', {})
        glb = rules.get(GLB, [])
        glb_opts = glb[1] if len(glb) > 1 and isinstance(glb[1], dict) else {}
        glb_ok = (bool(glb) and glb[0] in (2, 'error')
                  and glb_opts.get('checkGlobalObject') is True
                  and {'frames', 'parent', 'top'}.issubset(set(glb_opts.get('globalObjects', []))))
        raw = glb_opts.get('globals', []) if glb_opts else glb[1:]
        names = {g['name'] if isinstance(g, dict) else g for g in raw}
        prp = rules.get(PRP, [])
        prp_props = {p.get('property') for p in prp[1:] if isinstance(p, dict)}
        prp_ok = bool(prp) and prp[0] in (2, 'error') and {'sendBeacon', 'assign', 'replace'}.issubset(prp_props)
        syn = rules.get(SYN, [])
        syn_sels = [s.get('selector', '') if isinstance(s, dict) else s for s in syn[1:]]
        syn_ok = (bool(syn) and syn[0] in (2, 'error')
                  and any('ImportExpression:not(' in s for s in syn_sels)
                  and any('worker|sharedworker' in s for s in syn_sels))
        no_inline_ok = cfg.get('linterOptions', {}).get('noInlineConfig') is True
        ok = (glb_ok and must_have.issubset(names) and must_lack.isdisjoint(names)
              and prp_ok and syn_ok and no_inline_ok)
        if not ok:
            print('  %s glb_ok=%s prp_ok=%s syn_ok=%s no_inline=%s globals=%s'
                  % (rel, glb_ok, prp_ok, syn_ok, no_inline_ok, sorted(names)))
        results.append((ok, label))
    study_cases = [
        ('src/routes/home/+page.ts', True,
         'eslint config for src/routes/home/+page.ts holds the study-only import wall'),
        ('src/lib/features/home/x.ts', True,
         'eslint config for src/lib/features/home/x.ts holds the study-only import wall'),
        ('src/lib/data/x.ts', True,
         'eslint config for src/lib/data/x.ts holds the study-only import wall'),
        ('src/routes/record/+page.ts', False,
         'eslint config for src/routes/record/+page.ts omits the study-only import wall'),
        ('src/routes/accuracy-test/+page.ts', False,
         'eslint config for src/routes/accuracy-test/+page.ts omits the study-only import wall'),
        ('src/lib/features/accuracytest/x.ts', False,
         'eslint config for src/lib/features/accuracytest/x.ts omits the study-only import wall'),
    ]
    for rel, expect_study, label in study_cases:
        cfg, err = _eslint_config(npx, rel)
        if cfg is None:
            print(err)
            results.append((False, label))
            continue
        imp = cfg.get('rules', {}).get(IMP, [])
        opts = imp[1] if len(imp) > 1 and isinstance(imp[1], dict) else {}
        patterns = opts.get('patterns', [])
        has_study = any(isinstance(pat, dict) and pat.get('regex') == STUDY_ONLY_REGEX for pat in patterns)
        imp_on = bool(imp) and imp[0] in (2, 'error')
        ok = imp_on and (has_study is expect_study)
        if not ok:
            print('  %s imp_on=%s has_study=%s expect_study=%s patterns=%s'
                  % (rel, imp_on, has_study, expect_study, patterns))
        results.append((ok, label))
    return results


def main():
    for old in [*(WEB / 'tests').glob('__plant__*'), *WEB.glob('__plant__*')]:
        old.unlink()  # a leftover of a killed run
    with tempfile.TemporaryDirectory() as tmp:
        results = (eslint_plants() + config_plants() + rawtext_plants(Path(tmp)) + deps_plants(Path(tmp))
                   + guest_plants(Path(tmp)) + own_plants(Path(tmp)) + headers_plants(Path(tmp)) + build_mark_plants(Path(tmp)))
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
