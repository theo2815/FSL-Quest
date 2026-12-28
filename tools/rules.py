"""The rules check (S2-03, S4-05). Usage: python -X utf8 tools/rules.py shared/rules [supabase/tests]

Reads index.json ({ version, numbers, rules: [{ id, file, fr, apps }] }), the numbers file it names and every rule file
it lists ({ rule, about, examples: [{ name, input, expect, why? }] }). Checks their shapes, that numbers.json holds every
number in its order, and that every rule file in the folder is listed. Apps may list web, android and supabase; a rule
run by the server (supabase in apps) must be named as rule:<id> in some *.test.sql file under the third argument folder.
It never works out an example: the apps and server tests do.
Prints one FAIL <file>: <problem> line per problem, one INFO line of counts, then RESULT PASS or RESULT FAIL.
"""
import json, math, re, sys
from pathlib import Path

from content import checker_faults, checker_signs

NUMBERS = {  # every key numbers.json must hold, with its type; a later task may add keys
    'version': int, 'stars': {'one': int, 'two': int, 'three': int}, 'quizGate': int, 'finalQuestPass': int,
    'points': {'quizAnswer': int, 'cameraItem': int},
    'quizSize': {'quick': int, 'challenge': {'min': int, 'max': int}, 'finalQuest': {'min': int, 'max': int}, 'finalQuestCamera': int},
    'quizBuild': {'watchPickOptions': int, 'matchPairs': int, 'matchOneIn': int}, 'challenge': {'closeCallPercent': int},
    # syncItems, syncBytes, progressRows, personNameChars are proposed until confirmed by the owner (S4-08)
    'limits': {'nameChars': int, 'noteChars': int, 'lastMinuteSeconds': int,
               'syncItems': int, 'syncBytes': int, 'progressRows': int, 'personNameChars': int},
    'tries': {'base': int, 'demoReplay': bool, 'more': int}, 'practice': {'setSize': int, 'mistakesKept': int},
    'unlock': {'starsToOpenOtherCards': int}, 'badges': {'cameraProSigns': int},
    'signCheck': {'loadLimitSeconds': int, 'firstLoadLimitSeconds': int, 'tryWindowSeconds': int, 'cameraOffWithinMs': int,
                  'tooDarkBelow': float, 'edgeMargin': float, 'tooFarBelow': float},
}
NOT_RULES = {'index.json', 'text-examples.json'}  # text-examples.json has its own shape and check (verify.py)
APPS = {'web', 'android', 'supabase'}
SIGN_ID = re.compile(r'^sign-[a-z0-9-]+$')
REASONS = ('no-hand', 'partly-out', 'too-dark', 'too-far')
HINTS = ('light', 'distance', 'slower', 'move')
ANSWERS = ('matched', 'not-matched', 'cant-see')
CHECKER_FIELDS = {'kind', 'passLine', 'gap', 'holdMs', 'lookAlikes', 'examples', 'pathExamples', 'minMove', 'spread', 'depthWeight'}


def is_num(v):
    return type(v) in (int, float) and math.isfinite(v)


def _bad_text(s):
    return any(0xD800 <= ord(c) <= 0xDFFF or ord(c) < 0x20 or ord(c) == 0x7F for c in s)


def _has_surrogate(v):
    if isinstance(v, str):
        return any(0xD800 <= ord(c) <= 0xDFFF for c in v)
    if isinstance(v, list):
        return any(_has_surrogate(x) for x in v)
    if isinstance(v, dict):
        return any(_has_surrogate(k) or _has_surrogate(val) for k, val in v.items())
    return False


def _no_dup_keys(pairs):
    out = {}
    for k, v in pairs:
        if k in out:
            raise ValueError('duplicate key %s' % json.dumps(k))
        if _bad_text(k):
            raise ValueError('key contains control characters or surrogates')
        out[k] = v
    return out


def read(f, fails, shown=None, strict=False):
    try:
        text = f.read_text('utf-8')
        return json.loads(text, object_pairs_hook=_no_dup_keys) if strict else json.loads(text)
    except (OSError, ValueError, RecursionError) as e:
        fails.append((shown or f.name, 'cannot be read as JSON: %s' % e))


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
    if d['quizSize']['finalQuestCamera'] < 1:
        bad.append('quizSize.finalQuestCamera is %d, under 1' % d['quizSize']['finalQuestCamera'])
    sc = d['signCheck']
    for name in ('loadLimitSeconds', 'tryWindowSeconds'):
        if sc[name] < 1:
            bad.append('signCheck.%s is %d, under 1' % (name, sc[name]))
    if sc['firstLoadLimitSeconds'] < sc['loadLimitSeconds']:
        bad.append('signCheck.firstLoadLimitSeconds is %d, under loadLimitSeconds %d' % (sc['firstLoadLimitSeconds'], sc['loadLimitSeconds']))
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


def _check_frames(frames, shown, prefix, fails):
    for fi, fr in enumerate(frames):
        if not isinstance(fr, dict):
            fails.append((shown, prefix + 'frames[%d] is not an object' % fi))
            continue
        for field in sorted(set(fr) - {'t', 'light', 'aspect', 'hands'}):
            fails.append((shown, prefix + 'frames[%d].%s is a field the shape does not name' % (fi, field)))
        if 'aspect' in fr and not (is_num(fr['aspect']) and fr['aspect'] > 0):
            fails.append((shown, prefix + 'frames[%d].aspect must be a number above 0' % fi))
        if not is_num(fr.get('t')):
            fails.append((shown, prefix + 'frames[%d].t must be a number' % fi))
        light = fr.get('light')
        if not is_num(light) or not 0 <= light <= 1:
            fails.append((shown, prefix + 'frames[%d].light must be a number from 0 to 1' % fi))
        hands = fr.get('hands')
        if not isinstance(hands, list):
            fails.append((shown, prefix + 'frames[%d].hands is not a list' % fi))
            continue
        for hi, h in enumerate(hands):
            if not isinstance(h, dict):
                fails.append((shown, prefix + 'frames[%d].hands[%d] is not an object' % (fi, hi)))
                continue
            for field in sorted(set(h) - {'side', 'points'}):
                fails.append((shown, prefix + 'frames[%d].hands[%d].%s is a field the shape does not name' % (fi, hi, field)))
            if h.get('side') not in ('left', 'right'):
                fails.append((shown, prefix + 'frames[%d].hands[%d].side is %s, not left or right' % (
                    fi, hi, json.dumps(h.get('side')))))
            pts = h.get('points')
            if not isinstance(pts, list):
                fails.append((shown, prefix + 'frames[%d].hands[%d].points is not a list' % (fi, hi)))
            elif len(pts) != 21:
                fails.append((shown, prefix + 'frames[%d].hands[%d].points has %d points, needs 21' % (fi, hi, len(pts))))
            elif not all(isinstance(p, list) and len(p) == 3 and all(is_num(c) for c in p) for p in pts):
                fails.append((shown, prefix + 'frames[%d].hands[%d].points must hold 21 [x, y, z] number triples' % (fi, hi)))


def _check_entry(entry, label, shown, prefix, fails):
    if not isinstance(entry, dict):
        fails.append((shown, prefix + '%s is not an object' % label))
        return
    for field in sorted(set(entry) - CHECKER_FIELDS):
        fails.append((shown, prefix + '%s.%s is not a field of a checker entry' % (label, field)))
    kind = entry.get('kind')
    if kind not in ('hold', 'move'):
        fails.append((shown, prefix + '%s.kind is %s, not hold or move' % (label, json.dumps(kind))))
    for field in ('passLine', 'gap'):
        val = entry.get(field)
        if not is_num(val) or val <= 0:
            fails.append((shown, prefix + '%s.%s must be a number above 0' % (label, field)))
    la = entry.get('lookAlikes')
    if not isinstance(la, list) or not all(isinstance(s, str) and SIGN_ID.fullmatch(s) for s in la):
        fails.append((shown, prefix + '%s.lookAlikes must be a list of sign IDs' % label))
    ex = entry.get('examples')
    if not isinstance(ex, list) or not ex or not all(
            isinstance(row, list) and row and all(is_num(v) for v in row) for row in ex):
        fails.append((shown, prefix + '%s.examples must be a non-empty list of non-empty lists of numbers' % label))
    # version 2 (RG-5b): the weights of the entry's distances, both or neither
    if ('spread' in entry) != ('depthWeight' in entry):
        fails.append((shown, prefix + '%s: spread and depthWeight come together (version 2)' % label))
    sp = entry.get('spread', [1] * 63)
    if not (isinstance(sp, list) and len(sp) == 63 and all(is_num(v) and v >= 1e-6 for v in sp)):  # 1 / spread stays finite
        fails.append((shown, prefix + '%s.spread must be 63 numbers of at least 0.000001' % label))
    if 'depthWeight' in entry and not (is_num(entry['depthWeight']) and 0 <= entry['depthWeight'] <= 1):
        fails.append((shown, prefix + '%s.depthWeight must be a number from 0 to 1' % label))
    if kind == 'hold':
        if not is_num(entry.get('holdMs')) or entry['holdMs'] <= 0:
            fails.append((shown, prefix + '%s.holdMs must be a number above 0' % label))
        for field in ('pathExamples', 'minMove'):
            if field in entry:
                fails.append((shown, prefix + '%s.%s is only for kind move' % (label, field)))
    elif kind == 'move':
        if not is_num(entry.get('holdMs')) or entry['holdMs'] < 0:
            fails.append((shown, prefix + '%s.holdMs must be 0 or above' % label))
        if 'minMove' not in entry:
            fails.append((shown, prefix + '%s.minMove is required for kind move' % label))
        elif not is_num(entry['minMove']) or entry['minMove'] <= 0:
            fails.append((shown, prefix + '%s.minMove must be a number above 0' % label))
        if 'pathExamples' not in entry:
            fails.append((shown, prefix + '%s.pathExamples is required for kind move' % label))
        else:
            paths = entry['pathExamples']
            if not isinstance(paths, list) or not paths:
                fails.append((shown, prefix + '%s.pathExamples must be a non-empty list of 16-point paths' % label))
            else:
                for pi, path in enumerate(paths):
                    if not isinstance(path, list):
                        fails.append((shown, prefix + '%s.pathExamples[%d] is not a list' % (label, pi)))
                    elif len(path) != 16:
                        fails.append((shown, prefix + '%s.pathExamples[%d] has %d points, needs 16' % (label, pi, len(path))))
                    elif not all(isinstance(p, list) and len(p) == 2 and all(is_num(c) for c in p) for p in path):
                        fails.append((shown, prefix + '%s.pathExamples[%d] must hold 16 [dx, dy] number pairs' % (label, pi)))


def _signcheck_recording(d, shown, fails):
    for field in sorted(set(d) - {'version', 'hands', 'sign', 'take', 'fps', 'frames'}):
        fails.append((shown, '%s is a field the shape does not name' % field))
    if type(d.get('version')) is not int or d['version'] != 1:
        fails.append((shown, 'version is %s, not 1' % json.dumps(d.get('version'))))
    if d.get('hands') != 'owner':
        fails.append((shown, 'a recording must say hands owner'))
    if not isinstance(d.get('sign'), str) or not SIGN_ID.fullmatch(d['sign']):
        fails.append((shown, 'sign is %s, not a sign ID' % json.dumps(d.get('sign'))))
    if type(d.get('take')) is not int or d['take'] < 1:
        fails.append((shown, 'take must be a whole number, 1 or more'))
    if not is_num(d.get('fps')) or d['fps'] <= 0:
        fails.append((shown, 'fps must be a number above 0'))
    frames = d.get('frames')
    if not isinstance(frames, list) or not frames:
        fails.append((shown, 'frames must be a non-empty list'))
    else:
        _check_frames(frames, shown, '', fails)


def _signcheck_examples(d, shown, fails, v3=None):
    """v3 is (the checker schema, the sign ids) for a file of signcheck/v3/, whose one checker is of version 3."""
    letters = []
    if v3:
        net = d.get('checker')
        if not isinstance(net, dict) or net.get('version') != 3:
            fails.append((shown, 'checker is not a version 3 checker'))
            return 0
        bad = checker_faults(net, *v3)
        if bad:
            fails += [(shown, 'checker.' + b) for b in bad]
            return 0
        letters = checker_signs(net)
    for field in sorted(set(d) - {'version', 'rule', 'about', 'hands', 'examples'} - ({'checker'} if v3 else set())):
        fails.append((shown, '%s is a field the shape does not name' % field))
    if type(d.get('version')) is not int or d['version'] != 1:
        fails.append((shown, 'version is %s, not 1' % json.dumps(d.get('version'))))
    if d.get('rule') != 'signcheck':
        fails.append((shown, 'rule is %s, not "signcheck"' % json.dumps(d.get('rule'))))
    about = d.get('about')
    if not isinstance(about, str) or not about.strip():
        fails.append((shown, 'about is missing'))
    elif _bad_text(about):
        fails.append((shown, 'about must be one line with no control characters or surrogates'))
    if 'hands' not in d:
        fails.append((shown, 'hands is missing'))
    elif v3 and d['hands'] != 'synthetic':
        fails.append((shown, 'hands is %s, not synthetic' % json.dumps(d['hands'])))
    elif d['hands'] not in ('owner', 'synthetic'):
        fails.append((shown, 'hands is %s, not owner or synthetic' % json.dumps(d['hands'])))
    examples = d.get('examples')
    if not isinstance(examples, list) or not examples:
        fails.append((shown, 'has no example'))
        return 0
    names = set()
    for i, x in enumerate(examples):
        if not isinstance(x, dict):
            fails.append((shown, 'examples[%d] is not an object' % i))
            continue
        raw_name = x.get('name')
        has_name = isinstance(raw_name, str) and bool(raw_name.strip())
        bad_name = has_name and _bad_text(raw_name)
        ex_name = raw_name if (has_name and not bad_name) else 'examples[%d]' % i
        if not has_name:
            fails.append((shown, '%s has no name' % ex_name))
        elif bad_name:
            fails.append((shown, '%s has invalid name (control characters or surrogates)' % ex_name))
        for field in ('input', 'expect'):
            if not isinstance(x.get(field), dict):
                fails.append((shown, '%s has no %s object' % (ex_name, field)))
        for field in sorted(set(x) - {'name', 'input', 'expect', 'why'}):
            fails.append((shown, '%s has %s, a field the shape does not name' % (ex_name, field)))
        if 'why' in x and (not isinstance(x['why'], str) or not x['why'].strip() or _bad_text(x['why'])):
            fails.append((shown, '%s: why is one line of text' % ex_name))
        if ex_name in names:
            fails.append((shown, 'the example name %s is there twice' % ex_name))
        names.add(ex_name)
        prefix = ex_name + ': '
        inp = x.get('input')
        op = 'judge'
        if isinstance(inp, dict):
            for field in sorted(set(inp) - {'sign', 'frames', 'op'} - (set() if v3 else {'checker', 'others'})):
                fails.append((shown, prefix + 'input.%s is a field the shape does not name' % field))
            if 'op' in inp:
                op = inp['op']
                if op not in ('judge', 'features', 'frames') and not (v3 and op == 'scores'):
                    fails.append((shown, prefix + 'op is %s, not judge, features%s or frames' % (
                        json.dumps(op), ', scores' if v3 else '')))
            if not isinstance(inp.get('sign'), str) or not SIGN_ID.fullmatch(inp['sign']):
                fails.append((shown, prefix + 'sign is %s, not a sign ID' % json.dumps(inp.get('sign'))))
            elif v3 and inp['sign'] not in letters:
                fails.append((shown, prefix + 'sign %s is not a letter of the checker' % inp['sign']))
            if v3:
                if op == 'scores' and isinstance(inp.get('frames'), list) and len(inp['frames']) != 1:
                    fails.append((shown, prefix + 'a scores case has one frame'))
            elif 'checker' in inp:
                _check_entry(inp['checker'], 'checker', shown, prefix, fails)
            elif op in ('judge', 'frames'):
                fails.append((shown, prefix + 'checker is missing'))
            others = inp.get('others')
            sign_id = inp.get('sign')
            if 'others' in inp:
                if not isinstance(others, dict):
                    fails.append((shown, prefix + 'others is not an object'))
                else:
                    if isinstance(sign_id, str) and sign_id in others:
                        fails.append((shown, prefix + 'others must not name %s itself' % sign_id))
                    for oid, oentry in sorted(others.items()):
                        if not isinstance(oid, str) or not SIGN_ID.fullmatch(oid):
                            fails.append((shown, prefix + 'others.%s is not a sign ID' % oid))
                        _check_entry(oentry, 'others.%s' % oid, shown, prefix, fails)
                        if isinstance(oentry, dict) and isinstance(oentry.get('lookAlikes'), list) and oid in oentry['lookAlikes']:
                            fails.append((shown, prefix + 'others.%s.lookAlikes must not name %s itself' % (oid, oid)))
            if isinstance(inp.get('checker'), dict) and isinstance(inp['checker'].get('lookAlikes'), list):
                if isinstance(sign_id, str) and sign_id in inp['checker']['lookAlikes']:
                    fails.append((shown, prefix + 'checker.lookAlikes must not name %s itself' % sign_id))
                if op in ('judge', 'frames'):
                    others_map = others if isinstance(others, dict) else {}
                    for la in inp['checker']['lookAlikes']:
                        if isinstance(la, str) and la != sign_id and la not in others_map:
                            fails.append((shown, prefix + 'others has no entry for look-alike %s' % la))
            if not isinstance(inp.get('frames'), list):
                fails.append((shown, prefix + 'frames is not a list'))
            else:
                _check_frames(inp['frames'], shown, prefix, fails)
        exp = x.get('expect')
        if isinstance(exp, dict):
            if op == 'judge':
                for field in sorted(set(exp) - {'answer', 'reason', 'hint'}):
                    fails.append((shown, prefix + 'expect.%s is a field the shape does not name' % field))
                ans = exp.get('answer')
                if ans not in ANSWERS:
                    fails.append((shown, prefix + 'answer is %s, not matched, not-matched or cant-see' % json.dumps(ans)))
                if ans == 'cant-see':
                    if 'reason' not in exp:
                        fails.append((shown, prefix + 'cant-see needs a reason'))
                    elif exp['reason'] not in REASONS:
                        fails.append((shown, prefix + 'reason %s is not one of %s' % (
                            json.dumps(exp['reason']), ', '.join(REASONS))))
                elif 'reason' in exp:
                    fails.append((shown, prefix + 'reason is only for cant-see'))
                if ans == 'not-matched':
                    if 'hint' not in exp:
                        fails.append((shown, prefix + 'not-matched needs a hint'))
                    elif exp['hint'] not in HINTS:
                        fails.append((shown, prefix + 'hint %s is not one of %s' % (
                            json.dumps(exp['hint']), ', '.join(HINTS))))
                elif 'hint' in exp:
                    fails.append((shown, prefix + 'hint is only for not-matched'))
            elif op == 'frames':
                for field in sorted(set(exp) - {'usable', 'good', 'passedAt'}):
                    fails.append((shown, prefix + 'expect.%s is a field the shape does not name' % field))
                frames = inp.get('frames') if isinstance(inp, dict) and isinstance(inp.get('frames'), list) else []
                for field in ('usable', 'good'):
                    marks = exp.get(field)
                    if not isinstance(marks, list) or len(marks) != len(frames) or not all(type(m) is bool for m in marks):
                        fails.append((shown, prefix + 'expect.%s must be a list of %d booleans, one per frame' % (field, len(frames))))
                at = exp.get('passedAt', 'missing')
                if at is not None and not (is_num(at) and any(isinstance(f, dict) and f.get('t') == at for f in frames)):
                    fails.append((shown, prefix + 'expect.passedAt must be null or the t of one of the frames'))
            elif op == 'features':
                for field in sorted(set(exp) - {'features'}):
                    fails.append((shown, prefix + 'expect.%s is a field the shape does not name' % field))
                feats = exp.get('features')
                if not isinstance(feats, list) or not feats or not all(is_num(v) for v in feats):
                    fails.append((shown, prefix + 'expect.features must be a non-empty list of numbers'))
                elif v3 and len(feats) != 81:
                    fails.append((shown, prefix + 'expect.features must be a list of 81 numbers'))
            elif op == 'scores':
                for field in sorted(set(exp) - {'scores'}):
                    fails.append((shown, prefix + 'expect.%s is a field the shape does not name' % field))
                got = exp.get('scores')
                if not (isinstance(got, list) and len(got) == len(letters) and all(is_num(v) and 0 <= v <= 1 for v in got)):
                    fails.append((shown, prefix + 'expect.scores must be a list of %d numbers from 0 to 1' % len(letters)))
    return len(examples)


def signcheck(root, fails) -> int:
    """Check every *.json directly inside <root>/signcheck/ (S3-06a, F-240, F-263, F-428) and signcheck/v3/, the cases of a
    version 3 checker (SC-SMARTER-2a)."""
    folder = root / 'signcheck'
    if folder.is_symlink():
        fails.append(('signcheck', 'signcheck must not be a symlink'))
        return 0
    if not folder.is_dir():
        return 0
    total = 0
    files, sub, v3 = sorted(folder.iterdir()), folder / 'v3', None
    if sub.is_dir() and not sub.is_symlink():
        content = root.parent / 'content'
        v3 = (json.loads((content / 'schemas/checker.schema.json').read_text('utf-8')), {p.stem for p in (content / 'signs').glob('*.json')})
        files += sorted(sub.iterdir())
    for f in files:
        shown = 'signcheck/' + f.relative_to(folder).as_posix()
        if f.is_symlink():
            fails.append((shown, 'symlink is not allowed in signcheck/'))
            continue
        if f.is_dir():
            if f != sub:
                fails.append((shown, 'sub-folder is not allowed in signcheck/'))
            continue
        if f.name in ('README.md', '.gitkeep'):
            continue
        if not f.name.endswith('.json'):
            fails.append((shown, 'only lowercase .json files, README.md or .gitkeep are allowed in signcheck/'))
            continue
        is_recording = f.name.lower().endswith('.hands.json')
        if is_recording and f.parent == sub:
            fails.append((shown, 'a recording is not allowed in v3/'))
            continue
        if is_recording and not f.name.endswith('.hands.json'):
            fails.append((shown, 'recording file name must end with lowercase .hands.json'))
        before = len(fails)
        d = read(f, fails, shown, strict=True)
        if len(fails) > before:
            continue
        if not isinstance(d, dict):
            fails.append((shown, 'is not an object'))
            continue
        if _has_surrogate(d):
            fails.append((shown, 'contains an unpaired UTF-16 surrogate'))
            continue
        if is_recording:
            _signcheck_recording(d, shown, fails)
        else:
            total += _signcheck_examples(d, shown, fails, v3 if f.parent == sub else None)
    return total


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
    examples_signcheck = signcheck(root, fails)
    for shown, problem in fails:
        print('FAIL %s: %s' % (shown, problem))
    print('INFO rules: %d rules, %d examples, %d signcheck examples' % (rules, examples, examples_signcheck))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
