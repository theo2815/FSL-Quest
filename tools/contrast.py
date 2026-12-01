"""Check the contrast of colour token pairs (UI-3; NFR-24).
Usage: python -X utf8 tools/contrast.py shared/tokens/tokens.css shared/tokens/pairs.txt

Each pairs.txt line is: <text-token> <background-token> normal|large   (a # starts a comment).
normal text needs 4.5 to 1; large text and icons need 3 to 1 (WCAG 2.1 AA).
A token is a CSS custom property holding #rgb, #rrggbb or var(--other-token).
Prints PASS or FAIL per pair, then RESULT PASS or RESULT FAIL.
"""
import re, sys

NEED = {'normal': 4.5, 'large': 3.0}


def read_tokens(path):
    text = re.sub(r'/\*.*?\*/', '', open(path, encoding='utf-8').read(), flags=re.S)
    return {m.group(1): m.group(2).strip() for m in re.finditer(r'--([\w-]+)\s*:\s*([^;]+);', text)}


def resolve(name, toks, seen=()):
    if name not in toks:
        raise ValueError('no token --%s in the tokens file' % name)
    v = toks[name]
    ref = re.fullmatch(r'var\(\s*--([\w-]+)\s*\)', v)
    if ref:
        if ref.group(1) in seen:
            raise ValueError('--%s refers to itself' % name)
        return resolve(ref.group(1), toks, seen + (name,))
    if not re.fullmatch(r'#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})', v):
        raise ValueError('--%s is "%s", not a #hex colour' % (name, v))
    h = v[1:].upper()
    return ''.join(c * 2 for c in h) if len(h) == 3 else h


def luminance(h):
    def channel(c):
        c = int(c, 16) / 255
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = (channel(h[i:i + 2]) for i in (0, 2, 4))
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def ratio(a, b):
    hi, lo = sorted((luminance(a), luminance(b)), reverse=True)
    return (hi + 0.05) / (lo + 0.05)


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    toks = read_tokens(sys.argv[1])
    results = []
    for n, raw in enumerate(open(sys.argv[2], encoding='utf-8'), 1):
        line = raw.split('#', 1)[0].strip()
        if not line:
            continue
        parts = line.split()
        if len(parts) != 3 or parts[2] not in NEED:
            results.append((False, 'line %d "%s": need <text-token> <background-token> normal|large' % (n, line)))
            continue
        fg, bg, kind = (p.removeprefix('--') for p in parts)
        try:
            r = ratio(resolve(fg, toks), resolve(bg, toks))
        except ValueError as e:
            results.append((False, '%s on %s: %s' % (fg, bg, e)))
            continue
        shown = int(r * 100) / 100  # rounded down, so a FAIL never prints the needed number
        results.append((r >= NEED[kind], '%s on %s (%s): %.2f to 1 (need %.1f)' % (fg, bg, kind, shown, NEED[kind])))
    if not results:
        results.append((False, 'no pairs in %s' % sys.argv[2]))
    for ok, text in results:
        print(('PASS ' if ok else 'FAIL ') + text)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
