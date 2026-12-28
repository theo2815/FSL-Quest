"""The content check (S2-02). Usage: python -X utf8 tools/content.py shared/content [--build dev|study|normal]

Reads only the folder it is given: signs/, lessons/, topics/, cards/, camera-list.json, checked against the shapes in
schemas/ by the small checker below (the shared CI job installs no pip package). Then: an id is its file name, no id is
used twice, every id a file names has a file, a sign that is not draft has its SR-17 record, a stand-in stays a stand-in,
the Alphabet card holds sign-a to sign-z once each in A to Z order (S2-18).
The draft mark of a content file is not the draft note inside shared/text, which this check never reads (F-070).
--build (S2-16, default dev): a normal build also fails on a draft sign, a sign with no full SR-17 record and a camera
list entry that has not passed (FR-21, SR-17, FR-47); dev and study allow all three. Those lines name the sign ID only.
Beside the folder: shared/models/checker.json, its shape and the camera-list cross-check (S3-06b), and each app's own
list, web/camera-list.json (S3-31aw) and android/camera-list.json (S3-31a), which switch signs on for dev and study builds
of that app only: in every build kind each of their signs needs a sign file and a checker entry. A normal build never
reads those lists, so the FR-47 line reads the shared list alone.
Prints one FAIL <file>: <problem> line per problem, one INFO line of counts, then RESULT PASS or RESULT FAIL.
"""
import json, math, re, sys
from pathlib import Path

KINDS = {'signs': 'sign', 'lessons': 'lesson', 'topics': 'topic', 'cards': 'card'}  # folder: shape
BUILDS = ['dev', 'study', 'normal']
SR17 = ['source', 'licence', 'reviewer', 'approved']


def check(value, shape, defs, at, bad):
    """The JSON Schema words the shapes use: $ref, const, enum, type, pattern, minimum, exclusiveMinimum, items,
    minItems, maxItems, required, properties. An object whose shape names its properties allows no other field."""
    if '$ref' in shape:
        shape = defs[shape['$ref'].split('/')[-1]]
    where = at or 'the file'
    if 'const' in shape and (value != shape['const'] or type(value) is not type(shape['const'])):  # True == 1 in Python
        return bad.append('%s is %s, the shape knows %s' % (where, json.dumps(value), json.dumps(shape['const'])))
    if 'enum' in shape and not any(value == e and type(value) is type(e) for e in shape['enum']):  # as const: True is not 1
        return bad.append('%s is %s, not one of %s' % (where, json.dumps(value), ', '.join(map(str, shape['enum']))))
    kind = shape.get('type')
    is_type = {'object': lambda v: isinstance(v, dict), 'array': lambda v: isinstance(v, list),
               'string': lambda v: isinstance(v, str), 'boolean': lambda v: isinstance(v, bool),
               'number': lambda v: type(v) in (int, float) and abs(v) <= sys.float_info.max,  # isfinite(10 ** 400) raises
               'integer': lambda v: type(v) is int, None: lambda v: True}
    if not is_type[kind](value):
        return bad.append('%s is not of type %s' % (where, kind))
    if kind in ('number', 'integer'):
        if 'minimum' in shape and not (value >= shape['minimum']):
            bad.append('%s is %s, under %s' % (where, value, shape['minimum']))
        if 'exclusiveMinimum' in shape and not (value > shape['exclusiveMinimum']):
            bad.append('%s is %s, not above %s' % (where, value, shape['exclusiveMinimum']))
    if kind == 'string' and 'pattern' in shape and not re.search(shape['pattern'], value):
        bad.append('%s is "%s", which does not match %s' % (where, value, shape['pattern']))
    if kind == 'array':
        lo, hi = shape.get('minItems', 0), shape.get('maxItems')
        if len(value) < lo or (hi is not None and len(value) > hi):
            need = str(lo) if lo == hi else '%d to %d' % (lo, hi) if hi is not None else 'at least %d' % lo
            bad.append('%s has %d items, the shape needs %s' % (where, len(value), need))
        for i, item in enumerate(value):
            check(item, shape.get('items', {}), defs, '%s[%d]' % (at, i), bad)
    if kind == 'object':
        props = shape.get('properties', {})
        for name in shape.get('required', []):
            if name not in value:
                bad.append('%s is missing' % (at + '.' + name if at else name))
        for name, item in value.items():
            path = at + '.' + name if at else name
            if name in props:
                check(item, props[name], defs, path, bad)
            elif props and not shape.get('additionalProperties'):
                bad.append('%s is a field the shape does not name' % path)


def checker_faults(d, schema, known):
    """Every fault of a version 3 checker (SC-SMARTER-2a): its shape, then what the shape's words cannot say. known: the
    ids of the sign files. Also run by tools/rules.py and ml/build_checker.py."""
    bad = []
    check(d, {'$ref': '#/$defs/version3'}, schema['$defs'], '', bad)
    if bad:
        return bad
    letters, hidden, output = d['letters'], d['hidden'], d['output']
    units = len(hidden['weights'])
    bad += ['letters holds %s twice' % s for s in dict.fromkeys(letters) if letters.count(s) > 1]
    bad += ['letters names %s, which has no sign file' % s for s in letters if s not in known]
    sizes = [('hidden.bias', 'numbers', hidden['bias'], units), ('output.weights', 'rows', output['weights'], len(letters)),
             ('output.bias', 'numbers', output['bias'], len(letters))]
    sizes += [('output.weights[%d]' % i, 'numbers', row, units) for i, row in enumerate(output['weights'])]
    bad += ['%s has %d %s, not %d' % (at, len(got), what, want) for at, what, got, want in sizes if len(got) != want]
    bad += ['%s is over 1' % at for at, v in (('passLine', d['passLine']), ('hold.goodShare', d['hold']['goodShare'])) if v > 1]
    bad += ['hold.leadMs is over 10000'] if d['hold']['leadMs'] > 10000 else []
    if 'moves' in d:
        moving = [m['sign'] for m in d['moves']['signs']]
        bad += ['moves.signs names %s twice, or as a letter too' % s for s in dict.fromkeys(moving) if (letters + moving).count(s) > 1]
        bad += ['moves.signs names %s, which has no sign file' % s for s in moving if s not in known]
        bad += ['moves.signs[%d].point is not a point of the hand, 0 to 20' % i for i, m in enumerate(d['moves']['signs']) if m['point'] > 20]
        bad += ['moves.%s is over 1' % k for k in ('cost', 'handLine') if d['moves'][k] > 1]
        bad += ['moves.maxMs is over 10000'] if d['moves']['maxMs'] > 10000 else []
        for i, m in enumerate(d['moves']['signs']):
            bad += ['moves.signs[%d].%s is over 1' % (i, k) for k in ('passLine', 'minCos', 'minShare', 'minBend') if (max(m[k]) if isinstance(m[k], list) else m[k]) > 1]
            bad += ['moves.signs[%d].strokes[%d] is not of length 1' % (i, j) for j, v in enumerate(m['strokes']) if abs(math.hypot(*v) - 1) >= 1e-3]
    return bad


def checker_signs(d):
    """The signs a version 3 checker can judge: its letters, and the signs that move."""
    return d['letters'] + [m['sign'] for m in d.get('moves', {}).get('signs', [])]


def no_nonfinite(tok):
    raise ValueError('non-finite JSON number %s' % tok)


def listed(camera):
    return camera.get('signs') if isinstance(camera.get('signs'), list) else []


def main():
    args = sys.argv[1:]
    build = 'dev'
    if len(args) == 3 and args[1] == '--build' and args[2] in BUILDS:
        build = args.pop()
        args.pop()
    if len(args) != 1:
        sys.exit(__doc__)
    root = Path(args[0])
    shapes = {p.name[:-len('.schema.json')]: json.loads(p.read_text('utf-8')) for p in (root / 'schemas').glob('*.schema.json')}
    files = []  # (name shown, shape name, data)
    for folder, shape in KINDS.items():
        files += [('%s/%s' % (folder, f.name), shape, f) for f in sorted((root / folder).glob('*.json'))]
    files.append(('camera-list.json', 'camera-list', root / 'camera-list.json'))
    # The website bundles every JSON file under the folder (S2-16), so a file this check does not read is a fail.
    read = {f for _, _, f in files}
    fails = [(f.relative_to(root).as_posix(), 'not a content file: move it into its folder or out of the content')
             for f in sorted(root.rglob('*.json')) if f not in read and f.relative_to(root).parts[0] != 'schemas']
    data, ids = {}, {}  # ids: id -> the files that use it (as an id, a challenge.id or a finalQuest.id)
    for shown, shape, f in files:
        if shape not in shapes:
            fails.append((shown, 'no shape schemas/%s.schema.json' % shape))
            continue
        try:
            d = json.loads(f.read_text('utf-8'))
        except (OSError, ValueError) as e:
            fails.append((shown, 'cannot be read as JSON: %s' % e))
            continue
        bad = []
        check(d, shapes[shape], shapes[shape].get('$defs', {}), '', bad)
        fails += [(shown, b) for b in bad]
        if not isinstance(d, dict):
            continue
        data[shown] = (shape, d)
        if shape != 'camera-list':
            if d.get('id') != f.stem:
                fails.append((shown, 'id is %s, the file name says "%s"' % (json.dumps(d.get('id')), f.stem)))
            for used in [d.get('id'), (d.get('challenge') or {}).get('id'), (d.get('finalQuest') or {}).get('id')]:
                if isinstance(used, str):
                    ids.setdefault(used, []).append(shown)
    for used, where in ids.items():
        if len(where) > 1:
            fails.append((where[1], 'the id %s is used twice, also in %s' % (used, where[0])))
    have = {shape: {d.get('id') for s, d in data.values() if s == shape and isinstance(d.get('id'), str)} for shape in KINDS.values()}

    def names(shown, field, shape, wanted):
        for w in wanted if isinstance(wanted, list) else [wanted]:
            if isinstance(w, str) and w not in have[shape]:
                fails.append((shown, '%s names %s, which has no file' % (field, w)))

    signs = 0
    for shown, (shape, d) in data.items():
        if shape == 'sign':
            signs += 1
            if d.get('draft') is not True and not isinstance(d.get('sr17'), dict):
                fails.append((shown, 'not draft, so it needs its sr17 record (source, licence, reviewer, approved)'))
            if str(d.get('id')).startswith('sign-standin-') and (d.get('draft') is not True or 'media' in d or 'sr17' in d):
                fails.append((shown, 'a stand-in sign stays draft, with no media and no sr17'))
            sr17 = d.get('sr17') if isinstance(d.get('sr17'), dict) else {}
            if build == 'normal' and d.get('draft') is not False:
                fails.append((d.get('id'), 'draft sign in a normal build (FR-21)'))
            if build == 'normal' and not all(isinstance(sr17.get(k), str) and sr17[k].strip() for k in SR17):
                fails.append((d.get('id'), 'no SR-17 record in a normal build (SR-17)'))
        elif shape == 'lesson':
            names(shown, 'signs', 'sign', d.get('signs'))
            names(shown, 'topic', 'topic', d.get('topic'))
        elif shape == 'topic':
            names(shown, 'lessons', 'lesson', d.get('lessons'))
            names(shown, 'card', 'card', d.get('card'))
        elif shape == 'card':
            names(shown, 'topics', 'topic', d.get('topics'))
        else:
            names(shown, 'signs', 'sign', [e.get('sign') for e in listed(d) if isinstance(e, dict)])
            if build == 'normal':
                fails += [(e.get('sign'), 'camera list entry is draft in a normal build (FR-47)')
                          for e in listed(d) if isinstance(e, dict) and e.get('state') != 'passed']
    # S3-06b (F-241, F-428): shared/models/checker.json shape and camera-list cross-check (every build kind). An entry
    # whose sign is not on the camera list sits dormant: the camera list alone switches a sign on (OS-4, 2026-12-11).
    checker_path = root.resolve().parent / 'models' / 'checker.json'
    entries = {}
    if checker_path.exists():
        if 'checker' not in shapes:
            fails.append(('checker.json', 'no shape schemas/checker.schema.json'))
        else:
            try:
                cd = json.loads(checker_path.read_text('utf-8'), parse_constant=no_nonfinite)
            except (OSError, ValueError) as e:
                fails.append(('checker.json', 'cannot be read as JSON: %s' % e))
            else:
                bad, defs = [], shapes['checker'].get('$defs', {})
                net = isinstance(cd, dict) and cd.get('version') == 3
                if net:
                    bad = checker_faults(cd, shapes['checker'], have['sign'])
                    if not bad:
                        entries = dict.fromkeys(checker_signs(cd))
                else:
                    check(cd, {'$ref': '#/$defs/versions1and2'}, defs, '', bad)
                fails += [('checker.json', b) for b in bad]
                if not net and isinstance(cd, dict) and isinstance(cd.get('signs'), dict):
                    entries = cd['signs']
                    for sign, entry in entries.items():
                        if not re.fullmatch(r'sign-[a-z0-9-]+', sign):
                            fails.append(('checker.json', 'signs.%s is not a sign id' % sign))
                        ebad = []
                        check(entry, {'$ref': '#/$defs/entry'}, defs, 'signs.' + sign, ebad)
                        fails += [('checker.json', b) for b in ebad]
                        if isinstance(entry, dict):
                            ekind = entry.get('kind')
                            if ekind == 'hold':
                                for field in ('pathExamples', 'minMove'):
                                    if field in entry:
                                        fails.append(('checker.json', 'signs.%s.%s is not allowed for kind hold' % (sign, field)))
                                hms = entry.get('holdMs')
                                if type(hms) in (int, float) and math.isfinite(hms) and not (hms > 0):
                                    fails.append(('checker.json', 'signs.%s.holdMs is %s, not above 0' % (sign, hms)))
                            elif ekind == 'move':
                                for field in ('pathExamples', 'minMove'):
                                    if field not in entry:
                                        fails.append(('checker.json', 'signs.%s.%s is missing' % (sign, field)))
                            if isinstance(entry.get('lookAlikes'), list) and sign in entry['lookAlikes']:
                                fails.append((sign, 'lists itself as a look-alike'))
                            v2 = cd.get('version') == 2  # RG-5b: version 2 weighs its distances; version 1 must not
                            for field in ('spread', 'depthWeight'):
                                if (field in entry) != v2:
                                    fails.append(('checker.json', 'signs.%s.%s is %s' % (
                                        sign, field, 'missing' if v2 else 'only for version 2')))
                            dw = entry.get('depthWeight')
                            if type(dw) in (int, float) and dw > 1:  # the schema has no maximum
                                fails.append(('checker.json', 'signs.%s.depthWeight is over 1' % sign))
    cam_entries = [e for e in listed(data.get('camera-list.json', ('', {}))[1]) if isinstance(e, dict)]
    for e in cam_entries:
        if e.get('state') == 'passed' and isinstance(e.get('sign'), str) and e['sign'] not in entries:
            fails.append((e['sign'], 'passed on the camera list and has no checker entry'))
    # S3-31aw, S3-31a (F-241, F-270): each app's list, the same sibling rule as checker_path; every sign needs a checker entry.
    for app in ('web', 'android'):
        app_path = root.resolve().parent.parent / app / 'camera-list.json'
        if not app_path.exists():
            continue
        shown = app + '/camera-list.json'
        try:
            ad = json.loads(app_path.read_text('utf-8'))
        except (OSError, ValueError) as e:
            fails.append((shown, 'cannot be read as JSON: %s' % e))
        else:
            bad = []
            check(ad, shapes['camera-list'], shapes['camera-list'].get('$defs', {}), '', bad)
            fails += [(shown, b) for b in bad]
            if isinstance(ad, dict):
                asigns = [e.get('sign') for e in listed(ad) if isinstance(e, dict)]
                names(shown, 'signs', 'sign', asigns)
                fails += [(shown, '%s has no checker entry' % w) for w in asigns if isinstance(w, str) and w not in entries]
    # S2-18 (F-183, FR-22): the Alphabet card holds sign-a to sign-z, each once, in A to Z order across its lessons.
    by = {(s, d['id']): d for s, d in data.values() if isinstance(d.get('id'), str)}
    strs = lambda v: [x for x in v if isinstance(x, str)] if isinstance(v, list) else []
    letters = [s for t in strs(by.get(('card', 'alphabet'), {}).get('topics'))
               for l in strs(by.get(('topic', t), {}).get('lessons')) for s in strs(by.get(('lesson', l), {}).get('signs'))]
    az = ['sign-' + c for c in 'abcdefghijklmnopqrstuvwxyz']
    alpha = ['the Alphabet lessons leave out %s' % s for s in az if s not in letters]
    alpha += ['the Alphabet lessons hold %s twice' % s for s in dict.fromkeys(letters) if letters.count(s) > 1]
    alpha += ['the Alphabet lessons hold %s, which is not a letter A to Z' % s for s in dict.fromkeys(letters) if s not in az]
    if not alpha and letters != az:
        alpha.append('the Alphabet lessons are not in A to Z order')
    fails += [('cards/alphabet.json', a) for a in alpha]
    for shown, problem in fails:
        print('FAIL %s: %s' % (shown, problem))
    count = lambda shape: sum(1 for s, _ in data.values() if s == shape)
    camera = len(listed(data.get('camera-list.json', ('', {}))[1]))
    print('INFO content: %d signs, %d lessons, %d topics, %d cards, %d camera-list signs'
          % (signs, count('lesson'), count('topic'), count('card'), camera))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
