"""Check the island map art before it ships (IM-2; NFR-12, NFR-24, NFR-53, SR-04).
Usage: python -X utf8 tools/map_assets.py [shared folder]
       python -X utf8 tools/map_assets.py --selftest

Reads <shared>/animations/map/ (default shared/ of this repo) and its manifest.json, which names the kind of every SVG:
  {"files": {"island-open.svg": {"kind": "island"}, "water-1.svg": {"kind": "water"}, "palm.svg": {"kind": "prop"}}}
Fails on: an SVG over the limit of its kind (KB = 1000 bytes; the limits are the plan's suggested ones, the art gate
IM-3 and IM-4 sets the real ones), a screen or the whole set over its limit (D18-2: a screen is one course folder
plus the shared files at the top level, 400 KB; the whole set 1,000 KB), an SVG with no manifest entry, a manifest entry that is not
an SVG in the folder or has no known kind, any other file (only the SVGs ship; generated pictures stay in review/),
a <text>, <script> or <image> element, a link to any file (the art works offline), and a folder with no SVG at all.
Prints FAIL per finding, one PASS or FAIL summary line, then RESULT PASS or RESULT FAIL.
"""
import json, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
KB = 1000
LIMITS = {'island': 40 * KB, 'water': 20 * KB, 'mist': 20 * KB, 'prop': 10 * KB}  # mist is a layer, like the water
SCREEN_LIMIT = 400 * KB  # one course folder plus the shared top-level files: what one quest map loads (D18-2)
SET_LIMIT = 1000 * KB  # every file in the folder, kept for offline use (D18-2)
BANNED = re.compile(r'<\s*(?:\w+:)?(text|tspan|textPath|script|image)\b', re.I)  # text, code or a bitmap in the art
OUTSIDE = re.compile(r'(?:href|src)\s*=\s*["\'](?!#)|url\(\s*["\']?(?!#)', re.I)  # a link to anything but an id in the file


def check(shared):
    folder = shared / 'animations/map'
    files = sorted(p for p in folder.rglob('*') if p.is_file()) if folder.is_dir() else []
    svgs = {p.relative_to(folder).as_posix(): p for p in files if p.suffix.lower() == '.svg'}
    fails = []
    if not svgs:
        return ['nothing was checked: no SVG under %s' % folder], 'no map art'
    manifest = folder / 'manifest.json'
    entries = json.loads(manifest.read_text('utf-8'))['files'] if manifest.is_file() else {}
    for p in files:
        rel = p.relative_to(folder).as_posix()
        if rel not in svgs and rel != 'manifest.json':
            fails.append('%s is not an SVG; only the SVGs and manifest.json belong in animations/map' % rel)
    for rel, entry in entries.items():
        kind = entry.get('kind') if isinstance(entry, dict) else None
        if rel not in svgs:
            fails.append('manifest.json names %s, which is not an SVG in animations/map' % rel)
        if kind not in LIMITS:
            fails.append('manifest.json gives %s the kind %r; use one of %s' % (rel, kind, ', '.join(LIMITS)))
    total = sum(p.stat().st_size for p in files)
    for rel, p in svgs.items():
        entry, size = entries.get(rel), p.stat().st_size
        kind = entry.get('kind') if isinstance(entry, dict) else None
        if rel not in entries:
            fails.append('%s has no manifest.json entry' % rel)
        elif kind in LIMITS and size > LIMITS[kind]:
            fails.append('%s is %d bytes; the %s limit is %d KB' % (rel, size, kind, LIMITS[kind] // KB))
        svg = p.read_text('utf-8', errors='replace')
        for m in sorted({m.group(1) for m in BANNED.finditer(svg)}):
            fails.append('%s holds a <%s> element; the art has no text, code or bitmap in it' % (rel, m))
        if OUTSIDE.search(svg):
            fails.append('%s links to a file outside itself; the art must work offline' % rel)
    shared_bytes = sum(p.stat().st_size for p in files if p.parent == folder)
    for course in sorted({p.relative_to(folder).parts[0] for p in files if p.parent != folder}):
        screen = shared_bytes + sum(p.stat().st_size for p in files if p.relative_to(folder).parts[0] == course and p.parent != folder)
        if screen > SCREEN_LIMIT:
            fails.append('the %s screen (its folder plus the shared files) is %d bytes; one screen is %d KB or less'
                         % (course, screen, SCREEN_LIMIT // KB))
    if total > SET_LIMIT:
        fails.append('the map set is %d bytes; the whole set is %d KB or less' % (total, SET_LIMIT // KB))
    return fails, '%d SVGs, %d bytes in all' % (len(svgs), total)


GOOD = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10"><defs><path id="a" d="M0 0h10v10z"/></defs>' \
       '<use href="#a" fill="url(#a)"/>%s</svg>'


def svg(path, size=0, extra=''):
    path.parent.mkdir(parents=True, exist_ok=True)
    body = GOOD % extra
    path.write_text(body.replace('</svg>', '<!--%s--></svg>' % ('x' * max(0, size - len(body) - 7))), 'utf-8')


def good_set(folder):
    """One island, one water layer, one mist layer and one prop that pass, with their manifest."""
    kinds = {'island-open.svg': 'island', 'water/water-1.svg': 'water', 'mist.svg': 'mist', 'palm.svg': 'prop'}
    for rel in kinds:
        svg(folder / rel)
    (folder / 'manifest.json').write_text(json.dumps({'files': {r: {'kind': k} for r, k in kinds.items()}}), 'utf-8')


def manifest(folder, change):
    f = folder / 'manifest.json'
    data = json.loads(f.read_text('utf-8'))
    change(data['files'])
    f.write_text(json.dumps(data), 'utf-8')


PLANTS = [  # (what is planted, how, the FAIL line the check must print)
    ('an island over 40 KB', lambda f: svg(f / 'island-open.svg', 40 * KB + 1),
     r'^FAIL island-open\.svg is 40001 bytes; the island limit is 40 KB'),
    ('a water layer over 20 KB', lambda f: svg(f / 'water/water-1.svg', 20 * KB + 1),
     r'^FAIL water/water-1\.svg is 20001 bytes; the water limit is 20 KB'),
    ('a mist layer over 20 KB', lambda f: svg(f / 'mist.svg', 20 * KB + 1),
     r'^FAIL mist\.svg is 20001 bytes; the mist limit is 20 KB'),
    ('a prop over 10 KB', lambda f: svg(f / 'palm.svg', 10 * KB + 1), r'^FAIL palm\.svg is 10001 bytes; the prop limit is 10 KB'),
    ('a screen over 400 KB', lambda f: [svg(f / ('course/island-%d.svg' % i), 39 * KB) for i in range(11)] and manifest(
        f, lambda m: m.update({'course/island-%d.svg' % i: {'kind': 'island'} for i in range(11)})),
     r'^FAIL the course screen \(its folder plus the shared files\) is \d+ bytes; one screen is 400 KB or less'),
    ('a set over 1,000 KB', lambda f: [svg(f / ('c%d/island-%d.svg' % (c, i)), 39 * KB) for c in range(4) for i in range(7)] and manifest(
        f, lambda m: m.update({'c%d/island-%d.svg' % (c, i): {'kind': 'island'} for c in range(4) for i in range(7)})),
     r'^FAIL the map set is \d+ bytes; the whole set is 1000 KB or less'),
    ('a <text> element', lambda f: svg(f / 'palm.svg', 0, '<text x="1">Lesson 1</text>'),
     r'^FAIL palm\.svg holds a <text> element'),
    ('a <script> element', lambda f: svg(f / 'palm.svg', 0, '<script>alert(1)</script>'),
     r'^FAIL palm\.svg holds a <script> element'),
    ('an <image> element', lambda f: svg(f / 'island-open.svg', 0, '<image href="#a"/>'),
     r'^FAIL island-open\.svg holds a <image> element'),
    ('a link to another host', lambda f: svg(f / 'island-open.svg', 0, '<use href="https://example.com/a.svg#b"/>'),
     r'^FAIL island-open\.svg links to a file outside itself'),
    ('a CSS url() to another file', lambda f: svg(f / 'mist.svg', 0, '<style>a{fill:url(other.svg#g)}</style>'),
     r'^FAIL mist\.svg links to a file outside itself'),
    ('an SVG with no manifest entry', lambda f: svg(f / 'boat.svg'), r'^FAIL boat\.svg has no manifest\.json entry'),
    ('no manifest.json at all', lambda f: (f / 'manifest.json').unlink(), r'^FAIL island-open\.svg has no manifest\.json entry'),
    ('a manifest entry with no file', lambda f: manifest(f, lambda m: m.update({'flag.svg': {'kind': 'prop'}})),
     r'^FAIL manifest\.json names flag\.svg, which is not an SVG'),
    ('an unknown kind', lambda f: manifest(f, lambda m: m.update({'palm.svg': {'kind': 'tree'}})),
     r"^FAIL manifest\.json gives palm\.svg the kind 'tree'"),
    ('a generated picture beside the SVGs', lambda f: (f / 'island-open.png').write_bytes(b'\x89PNG'),
     r'^FAIL island-open\.png is not an SVG'),
    ('a folder with no SVG', lambda f: [p.unlink() for p in f.rglob('*.svg')], r'^FAIL nothing was checked'),
]


def selftest():
    def run(shared):
        p = subprocess.run([sys.executable, '-X', 'utf8', __file__, str(shared)], capture_output=True, text=True, encoding='utf-8')
        return p.returncode, p.stdout + p.stderr
    results = []
    with tempfile.TemporaryDirectory() as tmp:
        good = Path(tmp) / 'good'
        good_set(good / 'animations/map')
        code, out = run(good)
        results.append((code == 0 and out.rstrip().endswith('RESULT PASS') and 'FAIL' not in out, 'a good set passes'))
        code, out = run(Path(tmp) / 'none')
        results.append((code == 1 and re.search(r'^FAIL nothing was checked', out, re.M) is not None, 'caught a missing map folder'))
        for i, (what, plant, expect) in enumerate(PLANTS):
            root = Path(tmp) / ('plant%d' % i)
            good_set(root / 'animations/map')
            plant(root / 'animations/map')
            code, out = run(root)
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
        fails, summary = check(Path(args[0]) if args else ROOT / 'shared')
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as e:  # an unreadable manifest fails, never passes
        fails, summary = ['the map art does not read: %r' % e], 'no map art'
    for line in fails:
        print('FAIL ' + line)
    print('%s %s, %d findings' % ('FAIL' if fails else 'PASS', summary, len(fails)))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
