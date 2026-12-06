"""The content check (S2-02). Usage: python -X utf8 tools/content.py shared/content [--build dev|study|normal]

Reads only the folder it is given: signs/, lessons/, topics/, cards/, camera-list.json, checked against the shapes in
schemas/ by the small checker below (the shared CI job installs no pip package). Then: an id is its file name, no id is
used twice, every id a file names has a file, a sign that is not draft has its SR-17 record, a stand-in stays a stand-in,
the Alphabet card holds sign-a to sign-z once each in A to Z order (S2-18).
The draft mark of a content file is not the draft note inside shared/text, which this check never reads (F-070).
--build (S2-16, default dev): a normal build also fails on a draft sign, a sign with no full SR-17 record and a camera
list entry that has not passed (FR-21, SR-17, FR-47); dev and study allow all three. Those lines name the sign ID only.
Prints one FAIL <file>: <problem> line per problem, one INFO line of counts, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys
from pathlib import Path

KINDS = {'signs': 'sign', 'lessons': 'lesson', 'topics': 'topic', 'cards': 'card'}  # folder: shape
BUILDS = ['dev', 'study', 'normal']
SR17 = ['source', 'licence', 'reviewer', 'approved']


def check(value, shape, defs, at, bad):
    """The JSON Schema words the shapes use: $ref, const, enum, type, pattern, items, minItems, maxItems, required,
    properties. An object whose shape names its properties allows no other field."""
    if '$ref' in shape:
        shape = defs[shape['$ref'].split('/')[-1]]
    where = at or 'the file'
    if 'const' in shape and (value != shape['const'] or type(value) is not type(shape['const'])):  # True == 1 in Python
        return bad.append('%s is %s, the shape knows %s' % (where, json.dumps(value), json.dumps(shape['const'])))
    if 'enum' in shape and value not in shape['enum']:
        return bad.append('%s is %s, not one of %s' % (where, json.dumps(value), ', '.join(shape['enum'])))
    kind = shape.get('type')
    is_type = {'object': lambda v: isinstance(v, dict), 'array': lambda v: isinstance(v, list),
               'string': lambda v: isinstance(v, str), 'boolean': lambda v: isinstance(v, bool), None: lambda v: True}
    if not is_type[kind](value):
        return bad.append('%s is not of type %s' % (where, kind))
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
