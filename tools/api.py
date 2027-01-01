"""Check the contract with the server (S4-09; NFR-33, NFR-52). Usage: python -X utf8 tools/api.py shared/api shared/text [--base-ref origin/main]

Every error code of errors.json has a text key in shared/text. There is one example file per server function and no other.
Each example names a known error code and only form marks ("$any:...") its file explains. What is on main only grows: no
example and no error is removed, and no field of one is dropped or changes its type. With no such ref here, or outside a
git repo, that last part is left out, and an INFO line says so. Prints FAIL per finding, then RESULT PASS or RESULT FAIL.
"""
import argparse, json, re, sys
from pathlib import Path

import textkeys
from migrations import fork, git, names_at

FUNCTIONS = ('me', 'agree-notice', 'save-name', 'sync-progress', 'erase-unagreed', 'delete-account')
PATHS = {'rpc': '/rest/v1/rpc/', 'edge': '/functions/v1/'}
UTC, NOT_UTC = '2026-12-07T08:00:00.000Z', ('2026-12-07T08:00:00Z', '2026-12-07T08:00:00.000+08:00', '2026-12-07')


def marks(value):
    """Every "$any:..." string in a request or a reply."""
    if isinstance(value, dict):
        value = list(value.values())
    if isinstance(value, list):
        return [m for v in value for m in marks(v)]
    return [value] if isinstance(value, str) and '$any:' in value else []


def error_problems(data, text):
    fails, codes = [], [e.get('code') for e in data['errors']]
    for code in sorted({c for c in codes if codes.count(c) > 1}):
        fails.append('errors.json: the code "%s" is there twice' % code)
    for what, key in [('genericTextKey', data.get('genericTextKey'))] + [(e.get('code'), e.get('textKey')) for e in data['errors']]:
        if key not in text:
            fails.append('errors.json %s: the text key %s is not in shared/text' % (what, key))
        else:
            fails += ['errors.json %s: %s: %s' % (what, key, p) for p in textkeys.problems(text[key])]
    return fails


def example_problems(name, data, codes):
    fails, function, kind, dynamic = [], data.get('function'), data.get('kind'), data.get('dynamic', {})
    if str(function).replace('_', '-') + '.json' != name:
        fails.append('function is %r, not the one the file is named for' % function)
    if kind not in PATHS:
        fails.append('kind is %r, need one of %s' % (kind, ', '.join(PATHS)))
    elif data.get('path') != PATHS[kind] + str(function):
        fails.append('path is %r, need %s%s' % (data.get('path'), PATHS[kind], function))
    if data.get('method') != 'POST':
        fails.append('method is %r, need POST' % data.get('method'))
    for mark, pattern in dynamic.items():
        try:
            form = re.compile(pattern)
        except re.error as e:
            fails.append('%s does not compile: %s' % (mark, e))
            continue
        if mark == '$any:iso-utc' and (not form.search(UTC) or any(form.search(t) for t in NOT_UTC)):
            fails.append('%s must take %s and no other form' % (mark, UTC))
    examples = data.get('examples') or []
    if not examples:
        fails.append('no examples')
    names = [e.get('name') for e in examples]
    for e in examples:
        if not e.get('name') or names.count(e['name']) > 1:
            fails.append('the example name %r is empty or there twice' % e.get('name'))
        if 'error' in e and e['error'] not in codes:
            fails.append('%s: the error "%s" is not in errors.json' % (e.get('name'), e['error']))
        for mark in marks([e.get('request'), e.get('reply')]):
            if mark not in dynamic:
                fails.append('%s: "%s" is not explained in dynamic' % (e.get('name'), mark))
    return ['%s: %s' % (name, f) for f in fails]


def lost(old, new, at, ref):
    """What new dropped or changed the type of, against old. New fields are fine."""
    if type(old) is not type(new):
        return ['%s was %s on %s and is %s here' % (at, type(old).__name__, ref, type(new).__name__)]
    if isinstance(old, list):
        old, new = dict(enumerate(old)), dict(enumerate(new))
    if not isinstance(old, dict):
        return []
    found = []
    for key, value in old.items():
        where = '%s.%s' % (at, key)
        found += lost(value, new[key], where, ref) if key in new else ['%s is on %s and gone here' % (where, ref)]
    return found


def removed(name, old, new, ref):
    """What the file lost against ref: a whole example or error, or a field of one."""
    what, key, fields = ('error', 'code', None) if name == 'errors.json' else ('example', 'name', ('request', 'reply'))
    now, fails = {e.get(key): e for e in new.get(what + 's', [])}, []
    for e in old[what + 's']:
        if e[key] not in now:
            fails.append('%s: the %s "%s" is on %s and gone here' % (name, what, e[key], ref))
            continue
        for field in fields or e:
            if field in e:
                there = now[e[key]]
                fails += ['%s %s: %s' % (name, e[key], f) for f in (
                    lost(e[field], there[field], field, ref) if field in there else ['%s is on %s and gone here' % (field, ref)])]
    return fails


def problems(api, text_dir, ref):
    """(the findings, the INFO line)"""
    text = {k: e for f in sorted(text_dir.glob('*.json')) for k, e in json.loads(f.read_text('utf-8')).items()}
    need, have = {f + '.json' for f in FUNCTIONS} | {'errors.json'}, {p.name for p in api.glob('*.json')}
    fails = ['%s is missing' % n for n in sorted(need - have)]
    fails += ['%s is not the file of a server function' % n for n in sorted(have - need)]
    data = {}
    for name in sorted(need & have):
        try:
            data[name] = json.loads((api / name).read_text('utf-8'))
        except ValueError as e:
            fails.append('%s does not read as JSON: %s' % (name, e))
    codes = set()
    if 'errors.json' in data:
        fails += error_problems(data['errors.json'], text)
        codes = {e.get('code') for e in data['errors.json']['errors']}
    for name in data:
        if name != 'errors.json':
            fails += example_problems(name, data[name], codes)
    base = fork(api, ref)
    if base is None:
        return fails, 'no %s here: the examples on main were not compared' % ref
    old = names_at(api, base, '.json')
    for name in sorted(old & set(data)):
        fails += removed(name, json.loads(git(api, 'show', '%s:./%s' % (base, name))), data[name], ref)
    return fails, 'compared with %s: %d files there, %d here' % (ref, len(old), len(have))


def main():
    p = argparse.ArgumentParser()
    p.add_argument('api', type=Path)
    p.add_argument('text', type=Path)
    p.add_argument('--base-ref', default='origin/main')
    a = p.parse_args()
    fails, info = problems(a.api, a.text, a.base_ref)
    for line in fails:
        print('FAIL ' + line)
    print('INFO ' + info)
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
