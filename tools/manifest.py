"""Check the website's install manifest and its icons (S2-29b; F-035, FR-121).
Usage: python -X utf8 tools/manifest.py [web/static folder]
       python -X utf8 tools/manifest.py --selftest

Reads <static>/manifest.webmanifest (default web/static of this repo). Checks that name, short_name, start_url, scope,
theme_color and background_color are there and display is standalone; that theme_color and the theme-color of
web/src/app.html are the value of --c-primary in shared/tokens/tokens.css; that every icon file it names exists and is a PNG of the size it declares; and that one icon
is maskable at 512 px. --selftest plants three mistakes in a temp copy (a missing icon, a wrong size, no maskable icon)
and must see FAIL for each.
Prints FAIL per finding, one PASS or FAIL summary line, then RESULT PASS or RESULT FAIL.
"""
import json, re, shutil, struct, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FIELDS = ('name', 'short_name', 'start_url', 'scope', 'display', 'theme_color', 'background_color')


def png_size(path):
    b = path.read_bytes()[:24]
    if b[:8] != b'\x89PNG\r\n\x1a\n':
        return None
    return struct.unpack('>II', b[16:24])


def token(name):
    """A token's colour in tokens.css, following var(--other) to its value."""
    css = (ROOT / 'shared/tokens/tokens.css').read_text('utf-8')
    for _ in range(5):
        value = re.search(r'%s:\s*([^;]+);' % re.escape(name), css).group(1).strip()
        ref = re.fullmatch(r'var\((--[\w-]+)\)', value)
        if not ref:
            return value
        name = ref.group(1)
    raise ValueError('%s refers too deep' % name)


def check(static):
    m = json.loads((static / 'manifest.webmanifest').read_text('utf-8'))
    fails = ['%s is missing' % f for f in FIELDS if not m.get(f)]
    if m.get('display') and m['display'] != 'standalone':
        fails.append('display is %s, not standalone' % m['display'])
    primary = token('--c-primary')
    if m.get('theme_color') and m['theme_color'].lower() != primary.lower():
        fails.append('theme_color is %s, not --c-primary %s' % (m['theme_color'], primary))
    # The page's own theme-color repeats the colour (web/src/app.html), so it may not drift from the token either.
    meta = re.search(r'<meta name="theme-color" content="([^"]+)"', (ROOT / 'web/src/app.html').read_text('utf-8'))
    if not meta or meta.group(1).lower() != primary.lower():
        fails.append('app.html theme-color is %s, not --c-primary %s' % (meta.group(1) if meta else 'missing', primary))
    icons = m.get('icons') or []
    for icon in icons:
        src = icon.get('src', '')
        f = static / src.lstrip('/')
        if not src or not f.is_file():
            fails.append('icon %s is missing' % src)
            continue
        got = png_size(f)
        want = icon.get('sizes', '')
        if got is None or '%dx%d' % got != want:
            fails.append('icon %s is %s, it declares %s' % (src, '%dx%d' % got if got else 'not a PNG', want))
    if not any('maskable' in i.get('purpose', '').split() and i.get('sizes') == '512x512' for i in icons):
        fails.append('no icon has purpose maskable at 512x512')
    return fails, '%d icons' % len(icons)


def edit(static, change):
    f = static / 'manifest.webmanifest'
    m = json.loads(f.read_text('utf-8'))
    change(m)
    f.write_text(json.dumps(m, indent=2), 'utf-8')


PLANTS = [  # (what is planted, how, the FAIL line the check must print)
    ('a missing icon', lambda s: (s / 'icons/icon-192.png').unlink(), r'^FAIL icon /icons/icon-192\.png is missing'),
    ('a wrong size', lambda s: edit(s, lambda m: m['icons'][0].update(sizes='256x256')), r'^FAIL icon \S+ is 192x192, it declares 256x256'),
    ('no maskable icon', lambda s: edit(s, lambda m: [i.pop('purpose', None) for i in m['icons']]),
     r'^FAIL no icon has purpose maskable at 512x512'),
]


def selftest():
    def run(static):
        p = subprocess.run([sys.executable, '-X', 'utf8', __file__, str(static)], capture_output=True, text=True, encoding='utf-8')
        return p.returncode, p.stdout + p.stderr
    real = ROOT / 'web/static'
    code, out = run(real)
    results = [(code == 0 and out.rstrip().endswith('RESULT PASS'), 'the real files pass')]
    for what, plant, expect in PLANTS:
        with tempfile.TemporaryDirectory() as tmp:
            static = Path(tmp) / 'static'
            static.mkdir()
            shutil.copy(real / 'manifest.webmanifest', static)
            shutil.copytree(real / 'icons', static / 'icons')
            plant(static)
            code, out = run(static)
            results.append((code == 1 and re.search(expect, out, re.M) is not None and 'RESULT FAIL' in out, 'caught ' + what))
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


def main():
    args = sys.argv[1:]
    if args == ['--selftest']:
        return selftest()
    if len(args) > 1:
        sys.exit(__doc__)
    try:
        fails, summary = check(Path(args[0]) if args else ROOT / 'web/static')
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as e:  # an unreadable manifest fails, never passes
        fails, summary = ['the manifest does not read: %r' % e], 'no manifest'
    for line in fails:
        print('FAIL ' + line)
    print('%s %s, %d findings' % ('FAIL' if fails else 'PASS', summary, len(fails)))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
