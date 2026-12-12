"""Check that no lesson or Sign Check text shows a score, a percent or a confidence number (UI-8; FR-52, FR-41).
Usage: python -X utf8 tools/noscore.py shared/text <first SCR-nn> <last SCR-nn>
Looks at every entry whose screen is in the range, and every entry with no screen (S2-31b), in en, fil and ceb. Quiz counts such as "4 of 5 right" and
reward points are allowed; a percent sign, or a word for score, percent, confidence, accuracy or translator, is not.
The camera screens SCR-19 to SCR-22 also ban closeness words such as "almost" (F-498, FR-52), whatever the range; the
quiz lines elsewhere ("Almost!", "So close!") stay allowed.
The text may be a folder (every *.json in it) or one file. The keys in ALLOWED are never flagged.
Prints PASS or FAIL per finding, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys
from pathlib import Path

BANNED = re.compile(r'%|\b(score|percent|confidence|accuracy|translat\w*|iskor|porsiyento|porsyento|marka|kumpiyansa)\b', re.I)
CAMERA_BANNED = re.compile(r'\b(almost|nearly|so close|halos|muntik|hapit)\b', re.I)
CAMERA = range(19, 23)  # SCR-19 to SCR-22: Sign Check ready, signing, passed, missed
ALLOWED = {'s35.p'}  # SCR-35 "{n}% finished" is course progress (FR-65), not a sign score


def num(screen):
    m = re.fullmatch(r'SCR-(\d+)', screen or '')
    return int(m.group(1)) if m else None


def read(path):
    p = Path(path)
    data = {}
    for f in sorted(p.glob('*.json')) if p.is_dir() else [p]:
        data.update(json.loads(f.read_text('utf-8')))
    return data


def main():
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    data = read(sys.argv[1])
    lo, hi = num(sys.argv[2]), num(sys.argv[3])
    if lo is None or hi is None:
        sys.exit('the range must be two screen IDs like SCR-11 SCR-25')
    bad, seen = [], 0
    for key, e in data.items():
        screen = e.get('screen')
        n = num(screen)
        if key in ALLOWED or screen is not None and (n is None or not lo <= n <= hi) and n not in CAMERA:
            continue
        seen += 1
        for lang in ('en', 'fil', 'ceb'):
            m = BANNED.search(e.get(lang) or '') or n in CAMERA and CAMERA_BANNED.search(e.get(lang) or '')
            if m:
                bad.append('%s (%s, %s): "%s" in "%s"' % (key, screen or 'no screen', lang, m.group(0), e[lang]))
    for b in bad:
        print('FAIL ' + b)
    ok = seen > 0 and not bad
    print('%s %d entries on %s to %s, %s' % ('PASS' if ok else 'FAIL', seen, sys.argv[2], sys.argv[3],
          'none shows a score, a percent or a confidence word' if ok else '%d findings' % len(bad) if seen else 'no entries found'))
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
