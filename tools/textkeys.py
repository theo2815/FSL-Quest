"""Check the app's text files (UB-02; FR-16, NFR-29, NFR-56). Usage: python -X utf8 tools/textkeys.py shared/text

Every key is in one file only. Every entry has en, fil and ceb text with the same {slots} in each, a kind that is
instruction, label or message, and an icon when it is an instruction.
Prints FAIL per finding, one PASS or FAIL summary line, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys
from pathlib import Path

LANGS = ('en', 'fil', 'ceb')
KINDS = ('instruction', 'label', 'message')
SLOT = re.compile(r'\{(\w+)\}')


def problems(e):
    if not isinstance(e, dict):
        return ['the entry is not an object']
    found = ['no %s text' % l for l in LANGS if not (isinstance(e.get(l), str) and e[l].strip())]
    slots = {l: sorted(set(SLOT.findall(e[l]))) for l in LANGS if isinstance(e.get(l), str)}
    if len({tuple(s) for s in slots.values()}) > 1:
        found.append('the slots differ: ' + ', '.join('%s %s' % (l, s) for l, s in slots.items()))
    if e.get('kind') not in KINDS:
        found.append('kind is %r, need one of %s' % (e.get('kind'), ', '.join(KINDS)))
    if e.get('kind') == 'instruction' and not (isinstance(e.get('icon'), str) and e['icon'].strip()):
        found.append('an instruction with no icon')
    return found


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    files = sorted(Path(sys.argv[1]).glob('*.json'))
    fails, where = [], {}
    for f in files:
        try:
            data = json.loads(f.read_text('utf-8'))
            if not isinstance(data, dict):
                raise ValueError('the file must be one object of key: entry')
        except ValueError as e:
            fails.append('%s does not read as text JSON: %s' % (f.name, e))
            continue
        for key, e in data.items():
            where.setdefault(key, []).append(f.name)
            for p in problems(e):
                fails.append('%s %s: %s' % (f.name, key, p))
    for key, names in where.items():
        if len(names) > 1:
            fails.append('%s is in %d files: %s; a key lives in one file only' % (key, len(names), ', '.join(names)))
    if not files:
        fails.append('no *.json text files in %s' % sys.argv[1])
    for line in fails:
        print('FAIL ' + line)
    print('%s %d keys in %d files, %d findings' % ('FAIL' if fails else 'PASS', len(where), len(files), len(fails)))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
