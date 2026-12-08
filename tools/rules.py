"""The rules check (S2-03, S4-05). Usage: python -X utf8 tools/rules.py shared/rules [supabase/tests]

Reads index.json ({ version, numbers, rules: [{ id, file, fr, apps }] }), the numbers file it names and every rule file
it lists ({ rule, about, examples: [{ name, input, expect, why? }] }). Checks their shapes, that numbers.json holds every
number in its order, and that every rule file in the folder is listed. Apps may list web, android and supabase; a rule
run by the server (supabase in apps) must be named as rule:<id> in some *.test.sql file under the third argument folder.
It never works out an example: the apps and server tests do.
Prints one FAIL <file>: <problem> line per problem, one INFO line of counts, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys
from pathlib import Path

NUMBERS = {  # every key numbers.json must hold, with its type; a later task may add keys
    'version': int, 'stars': {'one': int, 'two': int, 'three': int}, 'quizGate': int, 'finalQuestPass': int,
    'points': {'quizAnswer': int, 'cameraItem': int},
    'quizSize': {'quick': int, 'challenge': {'min': int, 'max': int}, 'finalQuest': {'min': int, 'max': int}},
    'quizBuild': {'watchPickOptions': int, 'matchPairs': int, 'matchOneIn': int}, 'challenge': {'closeCallPercent': int},
    # syncItems, syncBytes, progressRows, personNameChars are proposed until confirmed by the owner (S4-08)
    'limits': {'nameChars': int, 'noteChars': int, 'lastMinuteSeconds': int,
               'syncItems': int, 'syncBytes': int, 'progressRows': int, 'personNameChars': int},
    'tries': {'base': int, 'demoReplay': bool, 'more': int}, 'practice': {'setSize': int, 'mistakesKept': int},
    'unlock': {'starsToOpenOtherCards': int}, 'badges': {'cameraProSigns': int},
    'signCheck': {'loadLimitSeconds': int, 'tryWindowSeconds': int, 'cameraOffWithinMs': int,
                  'tooDarkBelow': float, 'edgeMargin': float, 'tooFarBelow': float},
}
NOT_RULES = {'index.json', 'text-examples.json'}  # text-examples.json has its own shape and check (verify.py)
APPS = {'web', 'android', 'supabase'}


def read(f, fails):
    try:
        return json.loads(f.read_text('utf-8'))
    except (OSError, ValueError) as e:
        fails.append((f.name, 'cannot be read as JSON: %s' % e))


def plain(name):
    """A .json file name in this folder, never a path."""
    return isinstance(name, str) and name.endswith('.json') and not set('/\\') & set(name)


def numbers(d, shape, at, bad):
    for key, kind in shape.items():
        path = at + key
        if not isinstance(d, dict) or key not in d:
            bad.append('%s is missing' % path)
        elif isinstance(kind, dict):
            numbers(d[key], kind, path + '.', bad)
        elif type(d[key]) is not kind:  # type(), as True is an int in Python
            bad.append('%s is %s, not %s' % (path, json.dumps(d[key]), kind.__name__))
        elif kind is int and d[key] < 0:
            bad.append('%s is %d, under 0' % (path, d[key]))


def order(d, bad):
    s = d['stars']
    if not s['one'] < s['two'] < s['three'] <= 100:
        bad.append('stars must rise: one < two < three <= 100, it has %d, %d, %d' % (s['one'], s['two'], s['three']))
    for name, value in (('quizGate', d['quizGate']), ('finalQuestPass', d['finalQuestPass']),
                        ('challenge.closeCallPercent', d['challenge']['closeCallPercent'])):
        if value > 100:
            bad.append('%s is %d, over 100 percent' % (name, value))
    if d['quizBuild']['matchOneIn'] < 1:  # both apps divide by it
        bad.append('quizBuild.matchOneIn is %d, under 1' % d['quizBuild']['matchOneIn'])
    for name in ('challenge', 'finalQuest'):
        size = d['quizSize'][name]
        if size['min'] > size['max']:
            bad.append('quizSize.%s.min %d is over its max %d' % (name, size['min'], size['max']))
    sc = d['signCheck']
    for name in ('loadLimitSeconds', 'tryWindowSeconds'):
        if sc[name] < 1:
            bad.append('signCheck.%s is %d, under 1' % (name, sc[name]))
    if sc['cameraOffWithinMs'] < 1:
        bad.append('signCheck.cameraOffWithinMs is %d, under 1' % sc['cameraOffWithinMs'])
    elif sc['cameraOffWithinMs'] > 1000:
        bad.append('signCheck.cameraOffWithinMs is %d, over 1000' % sc['cameraOffWithinMs'])
    for name in ('tooDarkBelow', 'tooFarBelow'):
        if not 0 < sc[name] < 1:
            bad.append('signCheck.%s is %s, must be above 0 and under 1' % (name, sc[name]))
    if not 0 <= sc['edgeMargin'] < 0.5:
        bad.append('signCheck.edgeMargin is %s, must be from 0 up to under 0.5' % sc['edgeMargin'])
    lim = d['limits']
    for name in ('syncItems', 'syncBytes', 'progressRows', 'personNameChars'):
        if lim[name] < 1:
            bad.append('limits.%s is %d, under 1' % (name, lim[name]))


def rule_file(f, rid, fails):
    d = read(f, fails)
    if d is None:
        return 0
    if not isinstance(d, dict):
        fails.append((f.name, 'is not an object'))
        return 0
    for field in set(d) - {'rule', 'about', 'examples'}:
        fails.append((f.name, '%s is a field the shape does not name' % field))
    if d.get('rule') != rid:
        fails.append((f.name, 'rule is %s, index.json lists it as "%s"' % (json.dumps(d.get('rule')), rid)))
    if not isinstance(d.get('about'), str) or not d['about'].strip():
        fails.append((f.name, 'about is missing'))
    examples = d.get('examples')
    if not isinstance(examples, list) or not examples:
        fails.append((f.name, 'has no example'))
        return 0
    names = set()
    for i, x in enumerate(examples):
        if not isinstance(x, dict):
            fails.append((f.name, 'examples[%d] is not an object' % i))
            continue
        named = isinstance(x.get('name'), str) and x['name'].strip()
        shown = x['name'] if named else 'examples[%d]' % i
        if not named:
            fails.append((f.name, '%s has no name' % shown))
        for field in ('input', 'expect'):
            if not isinstance(x.get(field), dict):
                fails.append((f.name, '%s has no %s object' % (shown, field)))
        for field in set(x) - {'name', 'input', 'expect', 'why'}:
            fails.append((f.name, '%s has %s, a field the shape does not name' % (shown, field)))
        if 'why' in x and (not isinstance(x['why'], str) or '\n' in x['why']):
            fails.append((f.name, '%s: why is one line of text' % shown))
        if shown in names:
            fails.append((f.name, 'the example name %s is there twice' % shown))
        names.add(shown)
    return len(examples)


def main():
    if len(sys.argv) not in (2, 3):
        sys.exit(__doc__)
    root = Path(sys.argv[1])
    server_tests = Path(sys.argv[2]) if len(sys.argv) == 3 else None
    sql_texts = ([f.read_text('utf-8') for f in sorted(server_tests.rglob('*.test.sql'))]
                 if server_tests is not None and server_tests.is_dir() else [])
    fails, rules, examples = [], 0, 0
    index = read(root / 'index.json', fails)
    if not isinstance(index, dict):
        index = {}
        fails.append(('index.json', 'is not an object'))
    for field in set(index) - {'version', 'numbers', 'rules'}:
        fails.append(('index.json', '%s is a field the shape does not name' % field))
    if type(index.get('version')) is not int:
        fails.append(('index.json', 'version is not a whole number'))
    listed = set()
    if not plain(index.get('numbers')):
        fails.append(('index.json', 'numbers is %s, a .json file name in this folder' % json.dumps(index.get('numbers'))))
    else:
        listed.add(index['numbers'])
        f = root / index['numbers']
        d = read(f, fails) if f.is_file() else None
        if not f.is_file():
            fails.append(('index.json', 'numbers names %s, which has no file' % f.name))
        if d is not None:
            bad = []
            numbers(d, NUMBERS, '', bad)
            if not bad:
                order(d, bad)
            fails += [(f.name, b) for b in bad]
    entries = index.get('rules')
    if not isinstance(entries, list) or not entries:
        fails.append(('index.json', 'rules lists no rule, so there is nothing to run'))
        entries = []
    ids = set()
    for i, e in enumerate(entries):
        if not isinstance(e, dict):
            fails.append(('index.json', 'rules[%d] is not an object' % i))
            continue
        rid = e.get('id') if isinstance(e.get('id'), str) else 'rules[%d]' % i
        for field in set(e) - {'id', 'file', 'fr', 'apps'}:
            fails.append(('index.json', '%s has %s, a field the shape does not name' % (rid, field)))
        if not re.fullmatch(r'[a-z0-9]+(-[a-z0-9]+)*', rid):
            fails.append(('index.json', '%s: id is not written in lower case with dashes' % rid))
        if rid in ids:
            fails.append(('index.json', 'the id %s is there twice' % rid))
        ids.add(rid)
        fr = e.get('fr')
        if not isinstance(fr, list) or not all(isinstance(x, str) and re.fullmatch(r'FR-\d+', x) for x in fr):
            fails.append(('index.json', '%s: fr is %s, a list of FR- and digits' % (rid, json.dumps(fr))))
        apps = e.get('apps')
        valid_apps = isinstance(apps, list) and all(isinstance(a, str) and a in APPS for a in apps) and len(set(apps)) == len(apps)
        if not valid_apps:
            fails.append(('index.json', '%s: apps is %s, each once of web, android or supabase' % (rid, json.dumps(apps))))
        name = e.get('file')
        if not plain(name):
            fails.append(('index.json', '%s: file is %s, a .json file name in this folder' % (rid, json.dumps(name))))
            continue
        listed.add(name)
        if not (root / name).is_file():
            fails.append(('index.json', '%s names %s, which has no file' % (rid, name)))
            continue
        rules += 1
        examples += rule_file(root / name, rid, fails)
        if valid_apps and 'supabase' in apps:
            if server_tests is None:
                fails.append(('index.json', '%s: apps lists supabase, and no folder of server tests was given' % rid))
            elif not any(re.search(r'rule:%s(?![\w-])' % re.escape(rid), t) for t in sql_texts):
                fails.append(('index.json', '%s: apps lists supabase, and no file in supabase/tests names rule:%s' % (rid, rid)))
    for f in sorted(root.glob('*.json')):
        if f.name not in listed and f.name not in NOT_RULES:
            fails.append((f.name, 'a rule file that index.json has not listed'))
    for shown, problem in fails:
        print('FAIL %s: %s' % (shown, problem))
    print('INFO rules: %d rules, %d examples' % (rules, examples))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
