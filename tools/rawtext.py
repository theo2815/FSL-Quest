"""No raw values in the features (UB-04 website, UB-09 Android).
Usage: python -X utf8 tools/rawtext.py web/src    or    python -X utf8 tools/rawtext.py android/app/src

Website: scans <src>/lib/features/ and <src>/routes/ and fails on:
- words typed in the markup of a .svelte file: words come from shared/text through t() (FR-16, NFR-50).
  Gallery files (routes/gallery/, *.gallery.svelte) and sample files are left out of this line only;
- a colour value (hex, a colour function, a named colour in a style): colours are role tokens (NFR-24);
- a palette token (--p-*): screens use the role tokens (--c-*), as tokens.css says.
Android: scans <src>/<source set>/kotlin/features/**/*.kt and fails on:
- words typed in a string (text that is left once $templates are taken out): words come from text.t(TextKeys...).
  Sample files (*Samples.kt) and strings inside an annotation (@Suppress("x")) are left out of this line only;
- a colour value: Color(...), Color.Red (Color.Unspecified and Color.Transparent are not colours), a 0xAARRGGBB
  number, colorResource(), android.graphics.Color, a "#hex" string. Colours are Tokens.* (NFR-24).
Prints a FAIL line per find, then RESULT PASS or RESULT FAIL.
"""
import re, sys
from pathlib import Path

HEX = re.compile(r'#[0-9a-fA-F]{3,8}\b')  # {#each} and #lib/ are not hex
FUNC = re.compile(r'\b(rgba?|hsla?|hwb|lab|lch|oklab|oklch|color|color-mix)\(', re.I)
PALETTE = re.compile(r'--p-[\w-]+')
NAMED = set('''aliceblue antiquewhite aqua aquamarine azure beige bisque black blanchedalmond blue blueviolet brown
burlywood cadetblue chartreuse chocolate coral cornflowerblue cornsilk crimson cyan darkblue darkcyan darkgoldenrod
darkgray darkgreen darkgrey darkkhaki darkmagenta darkolivegreen darkorange darkorchid darkred darksalmon darkseagreen
darkslateblue darkslategray darkslategrey darkturquoise darkviolet deeppink deepskyblue dimgray dimgrey dodgerblue
firebrick floralwhite forestgreen fuchsia gainsboro ghostwhite gold goldenrod gray green greenyellow grey honeydew
hotpink indianred indigo ivory khaki lavender lavenderblush lawngreen lemonchiffon lightblue lightcoral lightcyan
lightgoldenrodyellow lightgray lightgreen lightgrey lightpink lightsalmon lightseagreen lightskyblue lightslategray
lightslategrey lightsteelblue lightyellow lime limegreen linen magenta maroon mediumaquamarine mediumblue mediumorchid
mediumpurple mediumseagreen mediumslateblue mediumspringgreen mediumturquoise mediumvioletred midnightblue mintcream
mistyrose moccasin navajowhite navy oldlace olive olivedrab orange orangered orchid palegoldenrod palegreen
paleturquoise palevioletred papayawhip peachpuff peru pink plum powderblue purple rebeccapurple red rosybrown royalblue
saddlebrown salmon sandybrown seagreen seashell sienna silver skyblue slateblue slategray slategrey snow springgreen
steelblue tan teal thistle tomato turquoise violet wheat white whitesmoke yellow yellowgreen'''.split())
# shortcut: only these attributes are read for typed words; add a name when a ui piece takes words under another prop.
TEXT_ATTRS = {'aria-label', 'aria-description', 'aria-roledescription', 'aria-placeholder', 'aria-valuetext', 'alt',
              'title', 'placeholder', 'label', 'text', 'line', 'hint', 'message',
              'words'}
LETTER = re.compile(r'[^\W\d_]')


def blank(m):
    """Remove a block but keep its line breaks, so line numbers stay right."""
    return '\n' * m.group(0).count('\n')


def skip_expr(s, i):
    """s[i] is '{': return the index after its matching '}', skipping strings."""
    depth = 0
    while i < len(s):
        c = s[i]
        if c in '\'"`':
            j = i + 1
            while j < len(s) and s[j] != c:
                j += 2 if s[j] == '\\' else 1
            i = j + 1
            continue
        depth += c == '{'
        depth -= c == '}'
        i += 1
        if depth == 0:
            return i
    return i


def words(s):
    """The letters left once {expressions} and &entities; are taken out, or ''."""
    out, i = [], 0
    while i < len(s):
        if s[i] == '{':
            i = skip_expr(s, i)
        else:
            out.append(s[i])
            i += 1
    text = ' '.join(re.sub(r'&#?\w+;', ' ', ''.join(out)).split())
    return text if LETTER.search(text) else ''


def markup_words(src):
    """(line, words) for each text run and text attribute in Svelte markup that holds typed words."""
    src = re.sub(r'<(script|style)\b.*?</\1\s*>', blank, src, flags=re.S | re.I)
    src = re.sub(r'<!--.*?-->', blank, src, flags=re.S)
    finds, i, start = [], 0, 0

    def text_run(end):
        w = words(src[start:end])
        if w:
            finds.append((start + len(src[start:end]) - len(src[start:end].lstrip()), w))

    while i < len(src):
        if src[i] == '{':
            text_run(i)
            i = skip_expr(src, i)
            start = i
        elif src[i] == '<' and re.match(r'[A-Za-z/!]', src[i + 1:i + 2]):
            text_run(i)
            j = i + 1
            while j < len(src) and src[j] != '>':
                if src[j] == '{':
                    j = skip_expr(src, j)
                elif src[j] in '"\'':
                    q, k = src[j], j + 1
                    while k < len(src) and src[k] != q:
                        k = skip_expr(src, k) if src[k] == '{' else k + 1
                    name = re.search(r'([\w:-]+)\s*=\s*$', src[i:j])
                    if name and name.group(1).lower() in TEXT_ATTRS and words(src[j + 1:k]):
                        finds.append((j + 1, words(src[j + 1:k])))
                    j = k + 1
                else:
                    j += 1
            i = start = j + 1
        else:
            i += 1
    text_run(len(src))
    return [(src.count('\n', 0, i) + 1, w) for i, w in finds]


def colours(path, src):
    """(line, kind, value) for each colour value and palette token."""
    src = re.sub(r'/\*.*?\*/|<!--.*?-->', blank, src, flags=re.S)
    src = re.sub(r'(^|\s)//[^\n]*', lambda m: m.group(1), src)  # not the // inside https://
    finds = [(m.start(), 'palette token', m.group(0)) for m in PALETTE.finditer(src)]
    finds += [(m.start(), 'colour value', m.group(0)) for r in (HEX, FUNC) for m in r.finditer(src)]
    styles = [m.span(1) if m.group(1) is not None else m.span(2)
              for m in re.finditer(r'<style\b[^>]*>(.*?)</style\s*>|\bstyle="([^"]*)"', src, re.S)]
    if path.suffix == '.css':
        styles = [(0, len(src))]
    for a, b in styles:
        for m in re.finditer(r':([^;{}]*)(?=;|}|$)', src[a:b]):  # declaration values only, never selectors
            for w in re.finditer(r'[a-zA-Z]+', m.group(1)):
                if w.group(0).lower() in NAMED:
                    finds.append((a + m.start(1) + w.start(), 'colour value', w.group(0)))
    return [(src.count('\n', 0, i) + 1, kind, v) for i, kind, v in finds]


def kotlin_split(src):
    """Split Kotlin source into its code, with comments, strings and chars blanked (line breaks kept), and its
    strings as (offset, text) with escapes and $templates taken out. A string inside a ${...} is a string of its own,
    and the rest of a ${...} is code."""
    n, code, strings, templates = len(src), list(src), [], []

    def char_end(i):  # src[i] is '
        i += 1
        i += (6 if src[i + 1:i + 2] == 'u' else 2) if src[i:i + 1] == '\\' else 1
        return i + 1

    def expr_end(i):  # src[i] is the { of ${: the index after its matching }
        depth = 0
        while i < n:
            if src[i] == '"':
                i = string_end(i)
                continue
            if src[i] == "'":
                i = char_end(i)
                continue
            depth += src[i] == '{'
            depth -= src[i] == '}'
            i += 1
            if depth == 0:
                break
        return i

    def string_end(i):  # src[i] is the first " of a string: the index after it ends, and the string kept
        start, raw = i, src.startswith('"""', i)
        i += 3 if raw else 1
        text = []
        while i < n:
            if raw and src.startswith('"""', i):
                i += 3
                while i < n and src[i] == '"':  # """a"""" ends with a quote inside
                    i += 1
                break
            if not raw and src[i] == '"':
                i += 1
                break
            if not raw and src[i] == '\\':
                i += 6 if src[i + 1:i + 2] == 'u' else 2
                text.append(' ')
            elif src.startswith('${', i):
                a, i = i + 1, expr_end(i + 1)
                templates.append((a, i))
                text.append(' ')
            elif src[i] == '$' and re.match(r'[A-Za-z_]', src[i + 1:i + 2]):
                i += 1 + re.match(r'\w+', src[i + 1:]).end()
                text.append(' ')
            else:
                text.append(src[i])
                i += 1
        strings.append((start, ''.join(text)))
        return i

    i = 0
    while i < n:
        if src.startswith('//', i):
            j = src.find('\n', i)
            j = n if j < 0 else j
        elif src.startswith('/*', i):  # Kotlin comments nest
            j, depth = i, 0
            while j < n:
                if src.startswith('/*', j):
                    depth, j = depth + 1, j + 2
                elif src.startswith('*/', j):
                    depth, j = depth - 1, j + 2
                    if depth == 0:
                        break
                else:
                    j += 1
        elif src[i] == '"':
            j = string_end(i)
        elif src[i] == "'":
            j = char_end(i)
        else:
            i += 1
            continue
        for k in range(i, min(j, n)):
            if code[k] != '\n':
                code[k] = ' '
        for a, b in templates:
            code[a:b] = kotlin_split(src[a:b])[0]
        templates.clear()
        i = j
    return ''.join(code), strings


KT_COLOUR = re.compile(r'\bColor\s*\(|\bColor\.(?!Unspecified\b|Transparent\b)[A-Z]\w*|\b0x[0-9A-Fa-f]{8}\b'
                       r'|\bcolorResource\s*\(|(?<![\w.])android\.graphics\.Color\b')


def kotlin_finds(src, sample):
    """(line, kind, value) for each typed word and colour value in a Kotlin file."""
    code, strings = kotlin_split(src)
    finds = [(m.start(), 'colour value', m.group(0)) for m in KT_COLOUR.finditer(code)]
    for start, text in strings:
        finds += [(start, 'colour value', m.group(0)) for m in HEX.finditer(text)]
        annotation = re.search(r'@[\w.:]+\s*\([^()]*$', code[max(0, start - 300):start])
        w = ' '.join(text.split())
        if not sample and not annotation and LETTER.search(w):
            finds.append((start, 'words typed in the code, use text.t(TextKeys...)', w))
    return [(src.count('\n', 0, i) + 1, kind, v) for i, kind, v in finds]


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    src_dir = Path(sys.argv[1])
    files = [f for d in ('lib/features', 'routes') for f in sorted((src_dir / d).rglob('*'))
             if f.suffix in ('.svelte', '.ts', '.js', '.css')]
    files += sorted(src_dir.glob('*/kotlin/features/**/*.kt'))  # Android: every source set (main, debug, test)
    fails = []
    for f in files:
        rel = f.relative_to(src_dir).as_posix()
        text = f.read_text('utf-8')
        if f.suffix == '.kt':
            found = kotlin_finds(text, f.name.endswith('Samples.kt'))
        else:
            found = colours(f, text)
        gallery = rel.startswith('routes/gallery/') or f.name.endswith(('.gallery.svelte', '.samples.ts'))
        if f.suffix == '.svelte' and not gallery:
            found += [(i, 'words typed in the markup, use t(key)', w) for i, w in markup_words(text)]
        for line, kind, v in sorted(found):
            fails.append('FAIL %s:%d %s: "%s"' % (rel, line, kind, v))
    print('\n'.join(fails) if fails else 'PASS %d files have no typed words, colour values or palette tokens' % len(files))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
