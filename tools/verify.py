"""Run every machine check of one part of the code folder (UI build plan, § Checks a machine runs).
Usage: python -X utf8 tools/verify.py shared

Prints the FAIL lines of each check and one PASS or FAIL line per check, then RESULT PASS or RESULT FAIL.
The parts web and android are added by the tasks that build them. The self-test is tools/selftest/run.py.
"""
import hashlib, json, re, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOOLS, SHARED = ROOT / 'tools', ROOT / 'shared'


def script(name, *args):
    """Run tools/<name>; it passes when it exits 0 and prints RESULT PASS."""
    p = subprocess.run([sys.executable, '-X', 'utf8', str(TOOLS / name), *map(str, args)],
                       capture_output=True, text=True, encoding='utf-8')
    lines = (p.stdout + p.stderr).splitlines()
    ok = p.returncode == 0 and 'RESULT PASS' in lines
    shown = [l for l in lines if not l.startswith(('PASS', 'RESULT'))] if not ok else []
    return ok, shown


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


def shared():
    text = SHARED / 'text'
    return [
        ('counts', counts),
        ('textkeys', lambda: script('textkeys.py', text)),
        ('words', lambda: script('words.py', text)),
        ('noscore', lambda: script('noscore.py', text, 'SCR-01', 'SCR-99')),
        ('contrast', lambda: script('contrast.py', SHARED / 'tokens/tokens.css', SHARED / 'tokens/pairs.txt')),
        ('text-examples', text_examples),
    ]


PARTS = {'shared': shared}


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
