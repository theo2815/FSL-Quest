"""Check Bao's packaged art, use catalog and lines (CH-11A; FR-16, FR-21, NFR-23, NFR-29, NFR-56, SR-11, SR-17).
Usage: python -X utf8 tools/bao_assets.py [shared folder] [--source <vault character/final folder>]
       python -X utf8 tools/bao_assets.py --selftest

Reads <shared>/animations/bao/catalog.json (default shared/ of this repo). Checks that:
- the catalog indexes exactly the approved stills (standing plus ten poses) and the nine faces, and every path is a
  relative path inside the bao folder to a file that exists, with no outside link in an SVG;
- each travel sheet is a PNG of frameWidth x frames by frameHeight, its cycle JSON is whole, and the swim waterline is an SVG;
- every body, face, cue and travel is used by a real UI state (tools/mockup-states.json), Blink through a cue;
- every line and label key is in <shared>/text, and each line has 12 words or fewer per language.
--source compares every packaged file's bytes to the vault original (run it on intake).
Prints FAIL per finding, one PASS or FAIL summary line, then RESULT PASS or RESULT FAIL.
"""
import json, re, shutil, struct, subprocess, sys, tempfile
from pathlib import Path, PurePosixPath

sys.dont_write_bytecode = True  # importing words.py must not leave tools/__pycache__ behind
from words import count, LANGS, MAX_WORDS

ROOT = Path(__file__).resolve().parent.parent
POSES = ('hello', 'look', 'hooray', 'almost', 'skip', 'offline', 'wait', 'ready', 'proud', 'rest')
BODIES = {'standing': 'mascot-front.svg', **{p: 'mascot-%s.svg' % p for p in POSES}}
FACES = {f: 'faces/bao-face-%s.svg' % f for f in
         ('almost', 'blink', 'determined', 'excited', 'happy', 'proud', 'sleepy', 'surprised', 'thinking')}
OUTSIDE = re.compile(r'(?:href|src)\s*=\s*["\'](?!#)|url\(\s*["\']?(?!#)')  # a link to anything but an id in the same file


def png_size(path):
    b = path.read_bytes()[:24]
    if b[:8] != b'\x89PNG\r\n\x1a\n':
        return None
    return struct.unpack('>II', b[16:24])


def check(shared, source=None):
    bao = shared / 'animations/bao'
    cat = json.loads((bao / 'catalog.json').read_text('utf-8'))
    states = {s for v in json.loads((ROOT / 'tools/mockup-states.json').read_text('utf-8')).values() for s in v}
    text = {}
    for f in sorted((shared / 'text').glob('*.json')):
        text.update(json.loads(f.read_text('utf-8')))
    fails, paths = [], []
    a = cat['assets']

    def path(where, rel):
        p = PurePosixPath(rel)
        if p.is_absolute() or '..' in p.parts or '\\' in rel or ':' in rel:
            fails.append('%s: %s is not a relative path inside animations/bao' % (where, rel))
        elif not (bao / rel).is_file():
            fails.append('%s: %s is missing' % (where, rel))
        else:
            paths.append(rel)
            return bao / rel

    for name, want, got in (('bodies', BODIES, a['bodies']), ('faces', FACES, a['faces'])):
        if got != want:
            fails.append('%s must index exactly the approved art: %s' % (name, ', '.join(sorted(
                {'%s=%s' % kv for kv in want.items()} ^ {'%s=%s' % kv for kv in got.items()}))))
        for key, rel in got.items():
            path('%s.%s' % (name, key), rel)
    for key, t in a['travel'].items():
        sheet, cycle = path('travel.%s.sheet' % key, t['sheet']), path('travel.%s.cycle' % key, t['cycle'])
        if sheet and cycle:
            c = json.loads(cycle.read_text('utf-8'))
            whole = all(isinstance(c.get(k), int) and c[k] > 0 for k in ('frameWidth', 'frameHeight', 'frames', 'fps')) \
                and isinstance(c.get('loop'), bool) and c.get('facing') in ('left', 'right')
            size = png_size(sheet)
            if not whole:
                fails.append('travel.%s: %s needs whole frameWidth, frameHeight, frames, fps, loop and facing' % (key, t['cycle']))
            elif size != (c['frameWidth'] * c['frames'], c['frameHeight']):
                fails.append('travel.%s: the sheet is %s, the cycle says %d frames of %dx%d' % (
                    key, size or 'not a PNG', c['frames'], c['frameWidth'], c['frameHeight']))
    if set(a['travel']) != {'walk', 'swim'} or 'waterline' not in a['travel'].get('swim', {}):
        fails.append('travel needs walk and swim, and swim needs its waterline')
    else:
        w = path('travel.swim.waterline', a['travel']['swim']['waterline'])
        if w and not w.read_text('utf-8').lstrip().startswith('<svg'):
            fails.append('travel.swim.waterline is not an SVG')
    for rel in paths:
        if rel.endswith('.svg') and OUTSIDE.search((bao / rel).read_text('utf-8')):
            fails.append('%s links to a file outside itself; the art must work offline' % rel)
        if source and (bao / rel).read_bytes() != (source / rel).read_bytes():
            fails.append('%s differs from the vault original %s' % (rel, source / rel))

    used = {'bodies': set(), 'faces': set(), 'cues': set(), 'travel': set()}
    for key, c in cat['cues'].items():
        if c.get('blink') and c['blink'] not in a['faces']:
            fails.append('cue %s: blink face %s is not in faces' % (key, c['blink']))
        for t in c.get('travel', []):
            if t not in a['travel']:
                fails.append('cue %s: travel %s is not in travel' % (key, t))
    lines = set()
    for key, u in cat['uses'].items():
        for kind, k in (('bodies', u['body']), ('faces', u['face']), ('cues', u.get('cue'))):
            if k is None:
                continue
            if k not in (cat['cues'] if kind == 'cues' else a[kind]):
                fails.append('use %s: %s %s is not in the catalog' % (key, kind, k))
            used[kind].add(k)
        if not u['states']:
            fails.append('use %s has no UI state' % key)
        for state, line in u['states'].items():
            if state not in states:
                fails.append('use %s: %s is not a UI state in tools/mockup-states.json' % (key, state))
            lines.add(line)
    for c in used['cues'] & set(cat['cues']):
        used['faces'].add(cat['cues'][c].get('blink'))
        used['travel'].update(cat['cues'][c].get('travel', []))
    for kind, have in (('bodies', a['bodies']), ('faces', a['faces']), ('cues', cat['cues']), ('travel', a['travel'])):
        for k in sorted(set(have) - used[kind]):
            fails.append('%s %s is not used by any UI state' % (kind, k))
    if cat['head'] not in a['faces']:
        fails.append('head %s is not in faces' % cat['head'])
    if set(cat['labels']) != set(POSES) | {'head'}:
        fails.append('labels need exactly the ten poses and head')
    for line in sorted(lines | set(cat['labels'].values())):
        if line not in text:
            fails.append('text key %s is not in shared/text' % line)
    for line in sorted(lines & set(text)):
        for lang in LANGS:
            if count(text[line].get(lang, '')) > MAX_WORDS:
                fails.append('%s (%s) has %d words; Bao says %d or fewer' % (line, lang, count(text[line][lang]), MAX_WORDS))
    summary = '%d bodies, %d faces, %d travel cycles, %d uses, %d lines' % (
        len(a['bodies']), len(a['faces']), len(a['travel']), len(cat['uses']), len(lines))
    return fails, summary


def edit_catalog(root, change):
    f = root / 'shared/animations/bao/catalog.json'
    cat = json.loads(f.read_text('utf-8'))
    change(cat)
    f.write_text(json.dumps(cat, ensure_ascii=False, indent=2), 'utf-8')


PLANTS = [  # (what is planted, how, the FAIL line the check must print)
    ('a missing portrait', lambda r: (r / 'shared/animations/bao/faces/bao-face-proud.svg').unlink(),
     r'^FAIL faces\.proud: faces/bao-face-proud\.svg is missing'),
    ('a sheet that disagrees with its cycle', lambda r: (r / 'shared/animations/bao/walk/bao-walk.json').write_text(
        '{"frameWidth": 256, "frameHeight": 256, "frames": 9, "fps": 10, "loop": true, "facing": "right"}', 'utf-8'),
     r'^FAIL travel\.walk: the sheet is \(2048, 256\), the cycle says 9 frames'),
    ('Blink left out of every cue', lambda r: edit_catalog(r, lambda c: [v.pop('blink', None) for v in c['cues'].values()]),
     r'^FAIL faces blink is not used'),
    ('a state that is not a UI state', lambda r: edit_catalog(r, lambda c: c['uses']['welcome']['states'].update(
        {'scr-99z': 's01.bubble'})), r'^FAIL use welcome: scr-99z is not a UI state'),
    ('a path outside the bao folder', lambda r: edit_catalog(r, lambda c: c['assets']['faces'].update(
        happy='../bao-face-happy.svg')), r'^FAIL faces\.happy: \.\./bao-face-happy\.svg is not a relative path'),
    ('a 13-word line', lambda r: long_line(r / 'shared/text/onboarding.json', 's01.bubble'),
     r'^FAIL s01\.bubble \(en\) has 13 words'),
]


def long_line(f, key):
    data = json.loads(f.read_text('utf-8'))
    data[key]['en'] = 'Watch the sign closely, then tap Next when you are ready to go.'
    f.write_text(json.dumps(data, ensure_ascii=False, indent=2), 'utf-8')


def selftest():
    def run(shared):
        p = subprocess.run([sys.executable, '-X', 'utf8', __file__, str(shared)], capture_output=True, text=True, encoding='utf-8')
        return p.returncode, p.stdout + p.stderr
    code, out = run(ROOT / 'shared')
    results = [(code == 0 and out.rstrip().endswith('RESULT PASS'), 'the real files pass')]
    for what, plant, expect in PLANTS:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for part in ('shared/animations/bao', 'shared/text'):
                shutil.copytree(ROOT / part, root / part)
            plant(root)
            code, out = run(root / 'shared')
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
    source = None
    if '--source' in args:
        i = args.index('--source')
        source = Path(args[i + 1])
        del args[i:i + 2]
    if len(args) > 1:
        sys.exit(__doc__)
    try:
        fails, summary = check(Path(args[0]) if args else ROOT / 'shared', source)
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as e:  # an unreadable catalog fails, never passes
        fails, summary = ['the catalog does not read: %r' % e], 'no catalog'
    for line in fails:
        print('FAIL ' + line)
    print('%s %s, %d findings' % ('FAIL' if fails else 'PASS', summary, len(fails)))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
