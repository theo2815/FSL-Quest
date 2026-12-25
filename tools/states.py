"""Which drawn states have a gallery sample (UB-05, android UB-10). Usage: python -X utf8 tools/states.py web|android [SCR-nn ... | --all]

The drawn states are tools/mockup-states.json (the mockups' figures, by screen ID). A sample names its state with
`mockup: 'scr-09a'` in a *.samples.ts file under web/src/lib/features/, or `mockup = "scr-09a"` in a *Samples.kt file
under android/app/src/debug/kotlin/features/ or, for test mode, android/app/src/study/kotlin/features/. For android the website-only screens (SCR-08, SCR-42) are not drawn states.
Fails when:
- a sample names a state that was never drawn;
- one state has two samples;
- with screen IDs (or --all for every screen): a state of those screens has no sample.
Always prints how many of all states have a sample.
Prints FAIL lines, an INFO line, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOCKUP = re.compile(r'''\bmockup\s*[:=]\s*['"]([^'"]+)['"]''')
WEB_ONLY = {'SCR-08', 'SCR-42'}
SAMPLE_FILES = {'web': (['web/src/lib/features'], '*.samples.ts'),
                'android': (['android/app/src/debug/kotlin/features', 'android/app/src/study/kotlin/features'], '*Samples.kt')}


def main():
    if len(sys.argv) < 2 or sys.argv[1] not in SAMPLE_FILES:
        sys.exit(__doc__)
    folders, pattern = SAMPLE_FILES[sys.argv[1]]
    drawn = json.loads((ROOT / 'tools/mockup-states.json').read_text('utf-8'))
    if sys.argv[1] == 'android':  # website only (the plan's suggested call 2): no Android screen
        drawn = {screen: states for screen, states in drawn.items() if screen not in WEB_ONLY}
    every = {s for states in drawn.values() for s in states}
    samples = Counter(m for folder in folders for f in sorted((ROOT / folder).rglob(pattern))
                      for m in MOCKUP.findall(f.read_text('utf-8')))
    asked = list(drawn) if '--all' in sys.argv[2:] else sys.argv[2:]
    bad = ['FAIL %s: a sample of a state that was never drawn (tools/mockup-states.json)' % m for m in samples if m not in every]
    bad += ['FAIL %s has two samples' % m for m, n in samples.items() if n > 1]
    for screen in asked:
        if screen not in drawn:
            bad.append('FAIL %s is not a screen in tools/mockup-states.json' % screen)
            continue
        bad += ['FAIL %s has no sample' % s for s in drawn[screen] if s not in samples]
    print('\n'.join(bad + ['INFO %d of %d states have a sample' % (len(every & set(samples)), len(every))]))
    print('RESULT ' + ('FAIL' if bad else 'PASS'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
