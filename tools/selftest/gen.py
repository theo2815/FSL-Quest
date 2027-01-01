"""Self-test of tools/gen_android.py (UB-08) and tools/gen_server.py (S4-09). Usage: python -X utf8 tools/selftest/gen.py

Checks the conversion rules on small inputs; the stale-file plants run through verify.py in tools/selftest/run.py.
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import json, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import gen_android as g  # noqa: E402
import gen_server as gs  # noqa: E402

CSS = """
:root {
  --p-sand: #FFF1D6;
  --c-bg: var(--p-sand);
  --c-bg-2: #ffe6b3;
  --text-md: 1rem;
  --text-2xl: clamp(1.75rem, 1.4rem + 1.5vw, 2.5rem);
  --space-1: 0.25rem;
  --tap-min: 3rem;
  --leading-body: 1.5;
  --weight-strong: 700;
  --dur-fast: 120ms;
  --ease-out: cubic-bezier(0.2, 0.8, 0.2, 1);
  --bp-tablet: 37.5em;
  --font-body: "Atkinson", system-ui;
}
@media (prefers-reduced-motion: reduce) {
  :root { --dur-fast: 0ms; }
}
"""


def stops(fn, *args):
    try:
        fn(*args)
    except (g.Stop, gs.Stop):
        return True
    return False


def cases():
    kt = g.tokens_kt(CSS)
    yield 'a role colour is resolved through var()', 'val cBg = Color(0xFFFFF1D6)' in kt
    yield 'a palette token is not written', 'pSand' not in kt
    yield 'a hex colour is upper-cased with full alpha', 'val cBg2 = Color(0xFFFFE6B3)' in kt
    yield 'a text size is sp', 'val textMd = 16.sp' in kt
    yield 'clamp() takes its smallest size', 'val text2xl = 28.sp' in kt
    yield 'a space is dp', 'val space1 = 4.dp' in kt
    yield 'the tap size is 48 dp', 'val tapMin = 48.dp' in kt
    yield 'a plain number is a Float', 'val leadingBody = 1.5f' in kt
    yield 'a weight is a FontWeight', 'val weightStrong = FontWeight(700)' in kt
    yield 'a time is milliseconds', 'val durFast = 120' in kt
    yield 'an easing is a CubicBezierEasing', 'val easeOut = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)' in kt
    yield 'a breakpoint is dp', 'val bpTablet = 600.dp' in kt
    yield 'a web-only token is left out', 'fontBody' not in kt
    yield 'reduced motion has its own values', 'object ReducedMotionTokens' in kt and kt.count('val durFast = 0') == 1
    yield 'an unknown form stops', stops(g.tokens_kt, ':root { --space-9: 4vw; }')
    yield 'an unknown var() stops', stops(g.tokens_kt, ':root { --c-x: var(--p-none); }')
    yield 'a circle is two arcs', g.shape('circle', {'cx': '12', 'cy': '12', 'r': '10'}) == \
        'M2,12a10,10 0 1,0 20,0a10,10 0 1,0 -20,0'
    yield 'a line is a move and a line', g.shape('line', {'x1': '10', 'x2': '14', 'y1': '2', 'y2': '2'}) == 'M10,2L14,2'
    yield 'a rect with rx has round corners', g.shape('rect', {'x': '3', 'y': '11', 'width': '18', 'height': '11', 'rx': '2'}) == \
        'M5,11h14a2,2 0 0 1 2,2v7a2,2 0 0 1 -2,2h-14a2,2 0 0 1 -2,-2v-7a2,2 0 0 1 2,-2z'
    yield 'an unknown shape stops', stops(g.shape, 'ellipse', {})
    svg = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" '
           'stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/>'
           '<circle cx="16.5" cy="7.5" r=".5" fill="currentColor"/></svg>')
    xml = g.vector_xml(svg)
    yield 'a stroke path keeps its stroke', 'android:pathData="M 20 6 9 17 l -5 -5"' in xml and 'android:strokeLineCap="round"' in xml
    yield 'packed arc flags are spaced', g.path_data('A2 2 0 0022 17a.5.5 0 0 1-.81.47') == 'A 2 2 0 0 0 22 17 a .5 .5 0 0 1 -.81 .47'
    yield 'a path with a missing number stops', stops(g.path_data, 'M20 6 9z')
    yield 'a path with an unknown letter stops', stops(g.path_data, 'M20 6 B 3 4')
    yield 'a filled shape is filled', 'android:fillColor="#FF000000"' in xml
    yield 'a transform stops', stops(g.vector_xml, svg.replace('<path ', '<path transform="rotate(4)" '))
    keys = g.text_keys_kt(['s01.title', 'btn.back'])
    yield 'a key becomes a name', 'val s01_title = TextKey("s01.title")' in keys and 'val btn_back' in keys
    yield 'two keys with one name stop', stops(g.text_keys_kt, ['a.b', 'a_b'])
    slots = g.text_keys_kt(['s13.count'], g.slot_names(['Sign {n} of {total}', 'Tanong {n} sa {total}']))
    yield 'each slot becomes a name, once', 'const val n = "n"' in slots and slots.count('const val n ') == 1 and 'const val total = "total"' in slots
    yield 'a line with no slot gives no name', 'const val' not in g.text_keys_kt(['a.b'], g.slot_names(['Start']))
    yield 'a slot that is a Kotlin keyword stops', stops(g.text_keys_kt, ['a.b'], g.slot_names(['{in}']))
    bao = g.bao_keys_kt({'assets': {'bodies': {'standing': 'x.svg', 'hooray': 'y.svg'}}, 'uses': {'lesson-start': {}}})
    yield 'a Bao pose and use become names', 'const val hooray = "hooray"' in bao and 'const val lesson_start = "lesson-start"' in bao
    yield 'a Bao use that is no Kotlin name stops', stops(g.bao_keys_kt, {'assets': {'bodies': {}}, 'uses': {'Lesson 1': {}}})
    yield 'text_keys_kt accepts camelCase key account.noticeVersion', \
        'val account_noticeVersion = TextKey("account.noticeVersion")' in g.text_keys_kt(['account.noticeVersion'])
    limits = {'nameChars': 60, 'noteChars': 500, 'lastMinuteSeconds': 60, 'syncItems': 100, 'syncBytes': 65536,
              'progressRows': 500, 'personNameChars': 40}
    sql = gs.numbers_sql({'limits': limits})
    yield 'gen_server writes private.limits() from numbers.json', 'function private.limits() returns jsonb' in sql and \
        json.loads(sql.split("select '")[1].split("'::jsonb")[0]) == limits
    yield 'gen_server stops when a limit key is missing', stops(gs.numbers_sql, {'limits': {'nameChars': 60}})
    yield 'gen_server stops when a limit is not a positive integer', stops(gs.numbers_sql, {'limits': {**limits, 'syncItems': 0}})


def main():
    results = []
    for what, ok in cases():
        results.append(ok)
        print(('PASS ' if ok else 'FAIL ') + what)
    print('RESULT ' + ('PASS' if all(results) else 'FAIL'))
    sys.exit(0 if all(results) else 1)


if __name__ == '__main__':
    main()
