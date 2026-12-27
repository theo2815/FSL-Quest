"""The Python judge passes the same examples as the website's (shared/rules/signcheck/), the version 3 cases of its folder v3/, and the
builder checks.

Usage: python -X utf8 ml/test_examples.py   (standard library only; run by tools/verify.py shared as "ml examples")
"""
import contextlib
import io
import json
import sys
import tempfile
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_checker  # noqa: E402
import features  # noqa: E402
import judge as judge_mod  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / 'shared/rules/signcheck'
problems = []
counts = {'judge': 0, 'features': 0, 'frames': 0, 'version 3': 0, 'builder': 0}


def fail(file, name, gave, expected):
    problems.append('FAIL %s: %s: gave %s, expected %s' % (file, name, gave, expected))


def run_examples(n):
    named = {}
    for path in sorted(p for p in FOLDER.glob('*.json') if not p.name.endswith('.hands.json')):
        for x in json.loads(path.read_text('utf-8'))['examples']:
            named[x['name']] = x
            inp, exp = x['input'], x['expect']
            if inp.get('op') == 'features':
                counts['features'] += 1
                got, want = features.normalize(inp['frames']), exp['features']
                if len(got) != len(want) or any(abs(a - b) > 1e-9 for a, b in zip(got, want)):
                    fail(path.name, x['name'], 'features of %d numbers' % len(got), 'the %d listed' % len(want))
                continue
            if inp.get('op') == 'frames':
                counts['frames'] += 1
                marks = list(map(judge_mod.frame_test(inp['checker'], n, inp.get('others')), inp['frames']))
                run = judge_mod.HOLD_START
                for m in marks:
                    run = judge_mod.hold_step(run, m, inp['checker']['holdMs'])
                got = {'usable': [m['usable'] for m in marks], 'good': [m['good'] for m in marks], 'passedAt': run['passedAt']}
                if got != exp:
                    fail(path.name, x['name'], json.dumps(got), json.dumps(exp))
                continue
            counts['judge'] += 1
            a = judge_mod.judge(inp['checker'], inp['frames'], n, inp.get('others'))
            want = {'kind': exp['answer']}
            if 'hint' in exp:
                want['hint'] = exp['hint']
            if 'reason' in exp:
                want['reason'] = exp['reason']
            if a != want:
                fail(path.name, x['name'], json.dumps(a, sort_keys=True), json.dumps(want, sort_keys=True))
    return named


def run_net_examples(n):
    """signcheck/v3/: the cases of a version 3 checker, one checker a file (SC-SMARTER-2a)."""
    ops = set()
    for path in sorted((FOLDER / 'v3').glob('*.json')):
        file = json.loads(path.read_text('utf-8'))
        entries = judge_mod.entries_of(file['checker'])
        for x in file['examples']:
            counts['version 3'] += 1
            op, sign, frames, exp = x['input']['op'], x['input']['sign'], x['input']['frames'], x['expect']
            ops.add(op)
            if op in ('features', 'scores'):
                got, limit = features.net_features(frames[0]), 1e-9
                if op == 'scores':
                    got, limit = judge_mod.net_scores(file['checker'], got), 1e-6
                if len(got) != len(exp[op]) or any(not abs(a - b) <= limit for a, b in zip(got, exp[op])):
                    fail('v3/' + path.name, x['name'], got, 'the %d %s listed' % (len(exp[op]), op))
                continue
            if op == 'frames':
                marks = list(map(judge_mod.frame_test(entries[sign], n), frames))
                got = {'usable': [m['usable'] for m in marks], 'good': [m['good'] for m in marks],
                       'passedAt': judge_mod.hold_run(entries[sign], marks)['passedAt']}
            else:
                got = judge_mod.judge(entries[sign], frames, n, entries)
                got['answer'] = got.pop('kind')
            if got != exp:
                fail('v3/' + path.name, x['name'], json.dumps(got), json.dumps(exp))
    # a depth that is no number (a file cannot hold one): the frame cannot be used, and the rest of the try still counts
    file = json.loads((FOLDER / 'v3/move-synthetic.json').read_text('utf-8'))
    entry = judge_mod.entries_of(file['checker'])['sign-j']
    frames = next(x for x in file['examples'] if x['name'] == 'v3-move-matches-at-15-a-second')['input']['frames']
    frames[8]['hands'][0]['points'][5][2], frames[9]['hands'][0]['points'][5][2] = float('nan'), float('inf')
    got = [i for i, m in enumerate(map(judge_mod.frame_test(entry, n), frames)) if not m['usable']], judge_mod.judge(entry, frames, n)
    if got != ([8, 9], {'kind': 'matched'}):
        fail('v3', 'a depth that is no number', got, 'frames 8 and 9 not usable, and matched')
    if ops != {'features', 'scores', 'frames', 'judge'}:
        fail('v3', 'every op has a case', sorted(ops), 'features, frames, judge, scores')


def takes_of(frames, count=3):
    """Take k is the frames with 0.002 * k added to x of points 5 to 8 (a slightly different take of one pose)."""
    out = []
    for k in range(count):
        take = []
        for f in frames:
            hands = [{'side': h['side'], 'points': [[p[0] + 0.002 * k if 5 <= i <= 8 else p[0], p[1], p[2]]
                                                    for i, p in enumerate(h['points'])]} for h in f['hands']]
            take.append({'t': f['t'], 'light': f['light'], 'hands': hands})
        out.append(take)
    return out


def check(name, ok, gave, expected):
    if not ok:
        fail('builder', name, gave, expected)


def builder_checks(named, n):
    # (i) two held poses: each gets an entry that matches its own left-out take and refuses the other pose
    counts['builder'] += 1
    a = takes_of(named['hold-matches-inside-line-for-hold-time']['input']['frames'])
    b = takes_of(named['hold-look-alike-pose-not-matched']['input']['frames'])
    ea = build_checker.build_entry('sign-a', a, {'sign-b': b}, n)
    eb = build_checker.build_entry('sign-b', b, {'sign-a': a}, n)
    check('(i) hold entry', ea['kind'] == 'hold' and ea['passLine'] > 0 and ea['gap'] > 0 and ea['holdMs'] > 0
          and ea['lookAlikes'] == ['sign-b'] and len(ea['examples']) == 3 and all(len(e) == 63 for e in ea['examples']),
          json.dumps({k: v for k, v in ea.items() if k != 'examples'}), 'passLine, gap, holdMs > 0, lookAlikes [sign-b], 3 examples of 63')
    left_out = build_checker.build_entry('sign-a', a[1:], {'sign-b': b}, n)
    got = (judge_mod.judge(left_out, a[0], n, {'sign-b': eb})['kind'], judge_mod.judge(left_out, b[0], n, {'sign-b': eb})['kind'])
    check('(i) hold judge', got == ('matched', 'not-matched'), got, ('matched', 'not-matched'))

    # (ii) a moving sign: path examples, minMove, mirrored paths, and holding still refused
    counts['builder'] += 1
    j = takes_of(named['move-j-matches']['input']['frames'])
    z = takes_of(named['move-z-matches']['input']['frames'])
    ej = build_checker.build_entry('sign-j', j, {'sign-z': z}, n)
    ez = build_checker.build_entry('sign-z', z, {'sign-j': j}, n)
    check('(ii) move entry', ej['kind'] == 'move' and ej['minMove'] > 0 and ej['lookAlikes'] == ['sign-z']
          and len(ej['pathExamples']) == 3 and all(len(p) == 16 and all(len(q) == 2 for q in p) for p in ej['pathExamples']),
          json.dumps({k: v for k, v in ej.items() if k not in ('examples', 'pathExamples')}), 'kind move, minMove > 0, 3 paths of 16 [dx, dy]')
    right = features.path_from_frames(named['move-j-matches']['input']['frames'])
    left = features.path_from_frames(named['move-j-left-hand-matches']['input']['frames'])
    mirrored = len(right) == 16 and len(left) == 16 and all(abs(p - q) <= 1e-9 for r, l in zip(right, left) for p, q in zip(r, l))
    check('(ii) path_from_frames mirror', mirrored, 'left and right paths differ', 'the same path within 1e-9')
    still = named['move-holding-still-fails-min-move']['input']['frames']
    got = (judge_mod.judge(ej, j[0], n, {'sign-z': ez})['kind'], judge_mod.judge(ej, still, n, {'sign-z': ez})['kind'])
    check('(ii) move judge', got == ('matched', 'not-matched'), got, ('matched', 'not-matched'))
    # frames whose scale is 0 are not usable (RG-5 Do 2a), so one usable frame is left: cant-see, never a crash
    flat = [{**f, 'hands': [{**h, 'points': h['points'][:9] + [list(h['points'][0])] + h['points'][10:]} for h in f['hands']]}
            if k else f for k, f in enumerate(j[0])]
    try:
        got = judge_mod.judge(ej, flat, n, {'sign-z': ez})
    except ZeroDivisionError:
        got = 'ZeroDivisionError'
    want = {'kind': 'cant-see', 'reason': 'too-far'}
    check('(ii) move judge, no path', got == want, got, want)

    # (iii) the same takes give the same JSON text
    counts['builder'] += 1
    once = json.dumps(build_checker.build_entry('sign-a', a, {'sign-b': b}, n), sort_keys=True)
    twice = json.dumps(build_checker.build_entry('sign-a', a, {'sign-b': b}, n), sort_keys=True)
    check('(iii) same text twice', once == twice, 'two different texts', 'one text')

    # (iv) a checker is built from the owner's hands and the OS-2c sources only (F-263, RG-2 F-443)
    counts['builder'] += 1
    ok = {'version': 1, 'hands': 'owner', 'sign': 'sign-a', 'take': 1, 'fps': 30, 'frames': a[0]}
    for claim in ('owner', 'os2c-drive', 'os2c-kaggle'):
        build_checker.read_recording({**ok, 'hands': claim})
    for why, change in [('claim', {'hands': 'someone'}), ('internet-temp claim', {'hands': 'internet-temp'}),
                        ('volunteer claim', {'hands': 'volunteer'}), ('version', {'version': True}), ('sign', {'sign': 'sign-q2'}),
                        ('take', {'take': '1'}), ('frames', {'frames': 'x'}), ('points', {'frames': [{**a[0][0], 'hands': [
                            {'side': 'right', 'points': a[0][0]['hands'][0]['points'][:20]}]}]}),
                        ('aspect', {'frames': [{**a[0][0], 'aspect': 0}]})]:
        try:
            build_checker.read_recording({**ok, **change})
            check('(iv) refuses a wrong ' + why, False, 'read', 'ValueError')
        except ValueError:
            pass

    # (v) each folder is one batch: two batches may each hold sign-a take 1; a copied take is refused anywhere (RG-2)
    counts['builder'] += 1
    with tempfile.TemporaryDirectory() as tmp:
        def put(batch, frames, claim='os2c-kaggle', take=1):
            (Path(tmp) / batch).mkdir(exist_ok=True)
            d = {**ok, 'hands': claim, 'take': take, 'frames': frames}
            (Path(tmp) / batch / ('sign-a.%d.%s.hands.json' % (take, claim))).write_text(json.dumps(d), 'utf-8')

        def load():
            try:
                return {s: len(t) for s, t in build_checker.load_takes(Path(tmp))[0].items()}  # counts, never points
            except ValueError as e:
                return 'ValueError: %s' % e
        put('one', a[0])
        put('two', a[1])
        got = load()
        check('(v) two batches keep both takes', isinstance(got, dict) and got == {'sign-a': 2}, got, {'sign-a': 2})
        put('three', a[0])
        got = load()
        check('(v) a copy in another batch', 'same frames' in str(got), got, 'ValueError: ... same frames ...')
        (Path(tmp) / 'three' / 'sign-a.1.os2c-kaggle.hands.json').unlink()
        put('two', a[2], claim='internet-temp')
        got = load()
        check('(v) an internet-temp take in a batch', 'hands must be one of' in str(got), got, 'ValueError: hands must be one of ...')
        (Path(tmp) / 'two' / 'sign-a.1.internet-temp.hands.json').unlink()
        # the same frames written 1 or 1.0 are one take
        put('three', json.loads(json.dumps(a[0]), parse_int=float))
        got = load()
        check('(v) a copy with 1.0 written 1', 'same frames' in str(got), got, 'ValueError: ... same frames ...')
        (Path(tmp) / 'three' / 'sign-a.1.os2c-kaggle.hands.json').unlink()
        # a file whose name says another claim, sign or take than its contents is refused (security review)
        put('three', a[2], claim='owner')
        (Path(tmp) / 'three' / 'sign-a.1.owner.hands.json').rename(Path(tmp) / 'three' / 'sign-a.1.os2c-drive.hands.json')
        got = load()
        check('(v) a name that says another claim', 'name' in str(got), got, 'ValueError: ... name ...')
        (Path(tmp) / 'three' / 'sign-a.1.os2c-drive.hands.json').rename(Path(tmp) / 'three' / 'sign-a.2.hands.json')
        got = load()
        check('(v) a name that says another take', 'name' in str(got), got, 'ValueError: ... name ...')
        (Path(tmp) / 'three' / 'sign-a.2.hands.json').rename(Path(tmp) / 'three' / 'sign-a.1.hands.json')
        check('(v) an owner take named as the recorder names it', load() == {'sign-a': 3}, load(), {'sign-a': 3})
        # a download the browser renamed is refused, not skipped (security review)
        (Path(tmp) / 'three' / 'sign-a.1.hands.json').rename(Path(tmp) / 'three' / 'sign-a.1.hands (1).json')
        got = load()
        check('(v) a renamed download', 'renamed' in str(got), got, 'ValueError: ... renamed ...')


def loader_checks(named):
    # (vi) a checker file with an unsupported version, a number that is not finite or a list of the wrong size is refused
    # before a judge reads it (RG-5; evaluate_field.py reads checkers through build_checker.validate)
    counts['builder'] += 1
    x = named['hold-matches-inside-line-for-hold-time']['input']
    e = x['checker']
    path = [[0.0, 0.0] for _ in range(16)]
    move = {**e, 'kind': 'move', 'minMove': 0.5, 'pathExamples': [path]}
    ok = {'version': 1, 'signs': {**x['others'], x['sign']: e, 'sign-j': move}}
    check('(vi) a well-formed checker', build_checker.validate(ok) == [], build_checker.validate(ok), [])
    for why, signs in [('passLine inf', {x['sign']: {**e, 'passLine': float('inf')}}),
                       ('gap nan', {x['sign']: {**e, 'gap': float('nan')}}),
                       ('holdMs under 0', {x['sign']: {**e, 'holdMs': -1}}),
                       ('a hold with holdMs 0', {x['sign']: {**e, 'holdMs': 0}}),
                       ('a hold with a minMove', {x['sign']: {**e, 'minMove': 0.5}}),
                       ('kind', {x['sign']: {**e, 'kind': 'wave'}}),
                       ('no example', {x['sign']: {**e, 'examples': []}}),
                       ('62 numbers', {x['sign']: {**e, 'examples': [e['examples'][0][1:]]}}),
                       ('a string', {x['sign']: {**e, 'examples': [e['examples'][0][1:] + ['0']]}}),
                       ('a 15-point path', {'sign-j': {**move, 'pathExamples': [path[1:]]}}),
                       ('no minMove', {'sign-j': {k: v for k, v in move.items() if k != 'minMove'}})]:
        bad = build_checker.validate({**ok, 'signs': {**ok['signs'], **signs}})
        check('(vi) refuses ' + why, bad != [], bad, 'a fault')
    for version in (99, True, '1'):
        bad = build_checker.validate({**ok, 'version': version})
        check('(vi) refuses version %r' % (version,), bad != [], bad, 'a fault')
    # version 2 (RG-5b): every entry carries spread (63 numbers above 0) and depthWeight (0 or above); version 1 neither
    v2 = {'spread': [1] * 63, 'depthWeight': 0}
    ok2 = {'version': 2, 'signs': {s: {**v, **v2} for s, v in ok['signs'].items()}}
    check('(vi) a well-formed version 2 checker', build_checker.validate(ok2) == [], build_checker.validate(ok2), [])
    for why, change in [('a version 2 entry with no spread', {'spread': None}),
                        ('a version 2 entry with no depthWeight', {'depthWeight': None}),
                        ('a spread of 62 numbers', {'spread': [1] * 62}),
                        ('a spread of 0', {'spread': [0] + [1] * 62}),
                        ('a spread of inf', {'spread': [float('inf')] + [1] * 62}),
                        ('a spread under 1e-6 (its weight would overflow)', {'spread': [1e-320] + [1] * 62}),
                        ('a depthWeight over 1', {'depthWeight': 2}),
                        ('a depthWeight under 0', {'depthWeight': -1}),
                        ('a depthWeight nan', {'depthWeight': float('nan')})]:
        e2 = {k: v for k, v in {**ok2['signs'][x['sign']], **change}.items() if v is not None}
        bad = build_checker.validate({**ok2, 'signs': {**ok2['signs'], x['sign']: e2}})
        check('(vi) refuses ' + why, bad != [], bad, 'a fault')
    bad = build_checker.validate({**ok, 'signs': {**ok['signs'], x['sign']: {**e, **v2}}})
    check('(vi) refuses a version 1 entry with spread', bad != [], bad, 'a fault')
    # version 3 (SC-SMARTER-2a): tools/content.py checker_faults, whose faults tools/selftest/run.py plants one by one
    net = json.loads((FOLDER / 'v3/net-synthetic.json').read_text('utf-8'))['checker']
    check('(vi) a well-formed version 3 checker', build_checker.validate(net) == [], build_checker.validate(net), [])
    for why, change in [('a pass line of inf', {'passLine': float('inf')}), ('80 means', {'mean': net['mean'][1:]}),
                        ('a letter twice', {'letters': net['letters'][:-1] + net['letters'][:1]}),
                        ('an unknown letter', {'letters': net['letters'][:-1] + ['sign-zz']}), ('saved examples', {'signs': {}})]:
        bad = build_checker.validate({**net, **change})
        check('(vi) refuses a version 3 checker with ' + why, bad != [], bad, 'a fault')


def export_checks():
    # (vii) a frozen candidate becomes a version 2 checker: one entry per letter with its own examples, every other letter
    # as a look-alike, the spread and depth weight on each entry; any claim but owner and OS-2c, E, G, T, another
    # matcher or feature set, an unsupported depth weight or a letter with no thresholds is refused (RG-5b)
    counts['builder'] += 1
    std = [1.0 if i % 3 == 2 else 0.5 for i in range(63)]
    ex = [[0.01 * k * (i % 3 != 2) for i in range(63)] for k in range(4)]
    thr = {'cutoff': 1.5, 'gap': 0.25, 'holdMs': 500}
    freeze = {'kind': 'raw', 'matcher': '1nn', 'zWeight': 0, 'classes': ['sign-a', 'sign-b', 'sign-c'], 'examples': ex,
              'labels': [0, 1, 0, 2], 'mean': [0.0] * 63, 'std': std, 'weight': [1.0, 1.0, 0.0] * 21,
              'thresholds': {s: thr for s in ('sign-a', 'sign-b', 'sign-c')}, 'claims': ['os2c-drive', 'os2c-kaggle'],
              'moves': {'sign-j': {'line': None, 'minMove': 1.0, 'paths': []}}}
    data, warns = build_checker.export(freeze)
    a = data['signs'].get('sign-a', {})
    check('(vii) a version 2 checker of the frozen letters', (data['version'], sorted(data['signs'])) == (2, ['sign-a', 'sign-b', 'sign-c']),
          (data['version'], sorted(data['signs'])), (2, ['sign-a', 'sign-b', 'sign-c']))
    want = {'kind': 'hold', 'passLine': 1.5, 'gap': 0.25, 'holdMs': 500, 'lookAlikes': ['sign-b', 'sign-c'],
            'examples': [ex[0], ex[2]], 'spread': std, 'depthWeight': 0}
    check('(vii) an entry of its own examples, every other letter as a look-alike', a == want, a, want)
    check('(vii) the export is a valid checker', build_checker.validate(data) == [], build_checker.validate(data), [])
    check('(vii) a move with no path is left out with a WARN line', 'sign-j' not in data['signs'] and any('sign-j' in w for w in warns),
          warns, 'a WARN line for sign-j')
    for why, change in [('the internet-temp claim', {'claims': ['os2c-drive', 'internet-temp']}),
                        ('no claim', {'claims': []}),
                        ('a flagged letter E', {'classes': ['sign-a', 'sign-b', 'sign-e'],
                                                'thresholds': {s: thr for s in ('sign-a', 'sign-b', 'sign-e')}}),
                        ('aligned features', {'kind': 'aligned'}), ('a 3nn matcher', {'matcher': '3nn'}),
                        ('a depth weight of 0.5', {'zWeight': 0.5, 'weight': [1.0, 1.0, 0.5] * 21}),
                        ('a weight that is not the depth weight', {'weight': [1.0] * 63}),
                        ('a letter with no thresholds', {'thresholds': {s: thr for s in ('sign-a', 'sign-b')}}),
                        ('a move with paths', {'moves': {'sign-j': {'line': 1.0, 'minMove': 1.0, 'paths': [[[0, 0]] * 16]}}}),
                        ('a move that is not an object', {'moves': {'sign-j': []}}),
                        ('fewer labels than examples', {'labels': [0, 1, 0]}),
                        ('a label of no class', {'labels': [0, 1, 0, 3]})]:
        try:
            build_checker.export({**freeze, **change})
            got = 'no error'
        except ValueError as e:
            got = 'ValueError: %s' % e
        check('(vii) refuses ' + why, got.startswith('ValueError'), got, 'ValueError')
    write_checks(freeze)


def write_checks(freeze):
    # (viii) an older checker is never written over shared/models/checker.json, the version 3 file, and is written anywhere
    # else. Run in a made code folder, so a fault here never touches the real file; the takes are stand-ins
    counts['builder'] += 1
    entries = {s: {'kind': 'hold', 'gap': 1.0} for s in build_checker.LETTERS}
    with tempfile.TemporaryDirectory() as tmp, mock.patch.multiple(
            build_checker, ROOT=Path(tmp), validate=lambda data: [], rates=lambda *a: (100, 100),
            load_takes=lambda folder: ({s: [[]] * 3 for s in entries}, {'owner'}), build_all=lambda takes, n: (entries, [])):
        live, other, frozen = Path(tmp) / 'shared/models/checker.json', Path(tmp) / 'old.json', Path(tmp) / 'freeze.json'
        live.parent.mkdir(parents=True)
        frozen.write_text(json.dumps(freeze), 'utf-8')
        for version, args in [(1, []), (1, ['takes']), (1, ['takes', str(live)]), (1, ['takes', str(live.parent / '../models/checker.json')]),
                              (2, ['--freeze', str(frozen)]), (2, ['--freeze', str(frozen), str(live)])]:
            live.write_bytes(b'the live file')
            out = io.StringIO()
            with mock.patch.object(sys, 'argv', ['build_checker.py', *args]), contextlib.redirect_stdout(out):
                code = build_checker.main()
            said = [x for x in out.getvalue().splitlines() if x.startswith('FAIL')]
            got = (code, live.read_bytes() == b'the live file', len(said), 'older than version 3' in ''.join(said))
            check('(viii) version %d with %s' % (version, args), got == (1, True, 1, True), got,
                  'exit 1, the file as it was, one FAIL line that names version 3')
        for version, args in [(1, ['takes', str(other)]), (2, ['--freeze', str(frozen), str(other)])]:
            other.unlink(missing_ok=True)
            with mock.patch.object(sys, 'argv', ['build_checker.py', *args]), contextlib.redirect_stdout(io.StringIO()):
                code = build_checker.main()
            got = (code, json.loads(other.read_text('utf-8'))['version'] if other.exists() else None)
            check('(viii) version %d to another path' % version, got == (0, version), got, (0, version))
        with contextlib.redirect_stdout(io.StringIO()):
            wrote = build_checker.write_checker(live, '{"version":3}')
        check('(viii) version 3 over the live file', wrote and live.read_bytes() == b'{"version":3}', live.read_bytes(), 'written')


def main():
    n = judge_mod.load_numbers()
    named = run_examples(n)
    run_net_examples(n)
    builder_checks(named, n)
    loader_checks(named)
    export_checks()
    for p in problems:
        print(p)
    total = sum(counts.values())
    print('INFO %d checks: %d judge examples, %d features examples, %d frames examples, %d version 3 examples, %d builder checks'
          % (total, counts['judge'], counts['features'], counts['frames'], counts['version 3'], counts['builder']))
    ok = not problems and counts['judge'] > 0 and counts['features'] > 0 and counts['frames'] > 0
    print('RESULT PASS' if ok else 'RESULT FAIL')
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
