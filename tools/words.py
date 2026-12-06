"""Check the screen text (UI-3, UB-02; NFR-56, FR-61). Usage: python -X utf8 tools/words.py shared/text

The text folder (or one file) maps each key to { "screen", "kind": "instruction" | "label" | "message", "icon", "en", "fil", "ceb" }.
Every entry needs a known kind. Every instruction needs an icon and en, fil and ceb text of 12 words or fewer each.
No line of the certificate screens (SCR-32, SCR-33), nor any line with no screen (its screen is unknown, S2-31b),
holds the whole word "proficient", "fluent" or "certified".
Prints PASS or FAIL per entry checked, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys
from pathlib import Path

MAX_WORDS = 12
LANGS = ('en', 'fil', 'ceb')
KINDS = ('instruction', 'label', 'message')
CERT_SCREENS = ('SCR-32', 'SCR-33')
CERT_BANNED = re.compile(r'\b(proficient|fluent|certified)\b', re.I)  # completion, never proficiency (FR-61)


def read(path):
    """A text folder (every *.json in it) or one file, as one dict of key: entry."""
    p = Path(path)
    data = {}
    for f in sorted(p.glob('*.json')) if p.is_dir() else [p]:
        part = json.loads(f.read_text('utf-8'))
        if not isinstance(part, dict):
            raise ValueError('%s must be one object of key: entry' % f.name)
        data.update(part)
    return data


def count(text):
    return len([w for w in text.split() if re.search(r'\w', w)])  # a lone dash or mark is not a word


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    results = []
    try:
        data = read(sys.argv[1])
    except ValueError as e:  # json.JSONDecodeError is a ValueError
        data = {}
        results.append((False, '%s does not read as ui-text JSON: %s' % (sys.argv[1], e)))
    instructions = 0
    for key, e in data.items():
        kind = e.get('kind') if isinstance(e, dict) else None
        if kind not in KINDS:
            results.append((False, '%s: kind is %r, need one of %s' % (key, kind, ', '.join(KINDS))))
            continue
        if e.get('screen') in CERT_SCREENS or e.get('screen') is None:
            for lang in LANGS:
                m = CERT_BANNED.search(e.get(lang) or '')
                if m:
                    results.append((False, '%s (%s, %s): "%s" may not be on the certificate screens; it says completion (FR-61)'
                                    % (key, e.get('screen') or 'no screen', lang, m.group(0))))
        if kind != 'instruction':
            continue
        instructions += 1
        problems, sizes = [], []
        icon = e.get('icon')
        if not (isinstance(icon, str) and icon.strip()):
            problems.append('no icon')
        for lang in LANGS:
            text = e.get(lang)
            if not (isinstance(text, str) and text.strip()):
                problems.append('no %s text' % lang)
                continue
            n = count(text)
            sizes.append('%s %d' % (lang, n))
            if n > MAX_WORDS:
                problems.append('%s has %d words' % (lang, n))
        detail = '; '.join(problems) if problems else ', '.join(sizes) + ' words, icon ' + icon
        results.append((not problems, '%s: %s (need an icon and %d words or fewer)' % (key, detail, MAX_WORDS)))
    if not instructions:
        results.append((False, 'no instruction entries in %s' % sys.argv[1]))
    for ok, text in results:
        print(('PASS ' if ok else 'FAIL ') + text)
    ok = bool(results) and all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
