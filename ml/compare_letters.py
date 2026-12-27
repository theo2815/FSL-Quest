"""Today's 21 still camera letters against 24, with E, G and T (SC-ALPHABET-1; FR-41, FR-47, FR-49, NFR-10, NFR-11). Local, offline
development only: it writes no file; build_checker.py --net writes the checker, with load_new, everything and net of here.

Usage: python -X utf8 ml/compare_letters.py <manifest.json> <build folder> <way>...   (numpy, from ml/requirements.txt)
  a way of compare_smarter.py, or "both set named", "both set number", "both set image"

The pick of SC-SMARTER-1 (net/both/variants/forgiving) taught 21 letters and taught 24, both judging the same tries
of compare_smarter's ways and conditions, with SEEDS training runs each. A way 'both set X' learns from both sources but the
capture set X, as the live file did from everything. E, G and T are read here from the rows that still wait for their FSL
form check (OS-2b). build_checker.py --net teaches them too since the owner's go for the dev and study builds (2026-12-27);
the letters stay draft, so a normal build has none. The 21's own tries
and the first seed are those of compare_smarter, so its scores come out again: check that before you read the rest.
clearly_worse is the bar the vault journal of SC-ALPHABET-1 set before a score was seen.
Only counts are printed. A letter's Drive row is one person's try: keep it private.
"""
import functools
import sys
from pathlib import Path
from unittest.mock import patch

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare_field as cf  # noqa: E402
import compare_smarter as cs  # noqa: E402
from build_checker import FLAGGED as NEW, LETTERS, MOVE_SIGNS, read_recording  # noqa: E402
from evaluate_field import digest, integrity, read_json  # noqa: E402
from judge import load_numbers  # noqa: E402

A21, A24 = cs.ASKED, [s for s in LETTERS if s not in MOVE_SIGNS]
AT = [A24.index(s) for s in A21]  # the place of each of the 21 among the 24
GROUPS24 = cf.GROUPS  # RG-4's look-alike groups, with E, G and T
SEEDS = (11, 12, 13)  # 11 is compare_smarter's; K->D was first run with 14 and 15 too
BOTH = tuple('both set ' + q for q in cs.SETS)
CLEAR, LOST_SEEDS = 0.10, 2  # the bar


def pairs_of(groups, asked):
    return [(asked.index(a), asked.index(b)) for g in groups for a in g for b in g if a != b]


PAIRS24 = pairs_of(GROUPS24, A24)
as_24 = functools.partial(patch.multiple, cs, ASKED=A24, PAIRS=PAIRS24)  # compare_smarter reads its letters from these two


def load_new(manifest, n):
    """E, G and T of both sources, in the shape of compare_smarter.load, with 0, 1, 2 as letters."""
    folder = Path(manifest).resolve().parent
    rows = [r for r in read_json(Path(manifest)) if r.get('performedSign') in NEW and r.get('intent') == 'correct']
    paths = [(folder / r['recordingRef']).resolve() for r in rows]
    if any(r['split'] == 'test' for r in rows) or not all(p.is_relative_to(folder) for p in paths):
        raise ValueError('a test row, or a recording outside the manifest folder')
    takes = [read_recording(p)['frames'] for p in paths]
    faults = integrity(rows, [digest(f) for f in takes])
    if faults:
        raise ValueError('; '.join(faults))
    out, r = {k: [] for k in ('kP', 'ky', 'kset', 'dP', 'dy', 'dhalf', 'drive', 'stills')}, np.random.default_rng(4)
    for c, s in enumerate(NEW):
        for q in cs.SETS:
            mine = [f[0] for f, row in zip(takes, rows)
                    if row['performedSign'] == s and row['split'] == 'fit' and cs.capture_set(row['sourceGroup']) == q]
            take = cf.take_arrays(mine, n)
            out['kP'].append(take['P'])
            out['ky'] += [c] * len(take['P'])
            out['kset'] += [q] * len(take['P'])
            usable = [f for f, ok in zip(mine, take['ok']) if ok]
            out['stills'] += [(s, cs.made_try(usable[i], r), q) for i in sorted(r.permutation(len(usable))[:cs.STILLS])]
        for f in (f for f, row in zip(takes, rows) if row['performedSign'] == s and row['split'] == 'calibration'):
            P = cs.take_of(f, n)['P'][::4]
            out['drive'].append((s, f))
            out['dP'].append(P)
            out['dy'] += [c] * len(P)
            out['dhalf'] += [i >= len(P) / 2 for i in range(len(P))]
    return {k: v if k in ('drive', 'stills') else np.concatenate(v) if k in ('kP', 'dP') else np.array(v) for k, v in out.items()}


def merged(a, b):
    """(hands, letters, calibration masks) of the 21 and of E, G and T as one, the letters as places in A24."""
    return (np.concatenate([a[0], b[0]]), np.concatenate([np.array(AT)[a[1]], np.array([A24.index(s) for s in NEW])[b[1]]]),
            [np.concatenate([p, q]) for p, q in zip(a[2], b[2])])


def everything(old, new):
    """All hands of both sources: what the checker of the apps learns from."""
    return merged(cs.both_but(None, old), cs.both_but(None, new))


def taught(way, old, new, with_new):
    """((training hands, letters, calibration masks), tries of the 21 and J and Z, tries of E, G and T). The letters are
    places in A24 with_new, else in A21."""
    def of(d):
        if way in BOTH:
            q = way.split()[-1]
            return (*cs.both_but(q, d), cs.way_of('set ' + q, d)[3])
        return cs.way_of(way, d)
    a, b = of(old), of(new)
    return merged(a, b) if with_new else a[:3], a[3], b[3]


def net(P, y, calib, pairs, seed=SEEDS[0]):
    """(model, line) of the pick with this training seed."""
    with patch.object(cs, 'train', functools.partial(cs.train, seed=seed)):
        return cs.fitted('net', 'both', True, P, y, calib, pairs)


def wide(good):
    """A good-frame test of the 21 letters as one of the 24: E, G and T are never good."""
    def test(P):
        out = np.zeros((len(P), len(A24)), dtype=bool)
        out[:, AT] = good(P)
        return out
    return test


def of_21(cell):
    """The 21 letters' part of a tally of 24: E, G and T neither asked nor signed, as compare_smarter counted."""
    right, wrong, total = cell
    signed = AT + [len(A24)]
    return right[AT], wrong[np.ix_(AT, signed)], total[signed]


def added(cells):
    return tuple(np.sum(x, axis=0) for x in zip(*cells))


def clearly_worse(before, after):
    """The present letters, and look-alike pairs of present letters, that lose CLEAR or more in the mean of the seeds."""
    (r0, w0, total), (r1, w1, _) = added(before), added(after)
    out = ['%s accepts %.0f%% > %.0f%%' % (A24[a][-1].upper(), 100 * r0[a] / total[a], 100 * r1[a] / total[a])
           for a in AT if total[a] and (r0[a] - r1[a]) / total[a] >= CLEAR - 1e-9]
    pairs = pairs_of(cs.GROUPS, A24)
    return out + ['%s lets in %s %.0f%% > %.0f%%' % (A24[a][-1].upper(), A24[b][-1].upper(), 100 * w0[a, b] / total[b], 100 * w1[a, b] / total[b])
                  for a, b in pairs if total[b] and (w1[a, b] - w0[a, b]) / total[b] >= CLEAR - 1e-9]


def judged(way, old, new, n, say=print):
    """{(21 or 24, seed): {condition: tally of 24}}: both nets on the same tries."""
    runs = {}
    for size in (21, 24):
        (P, y, calib), tries, tries2 = taught(way, old, new, size == 24)
        for seed in SEEDS:
            m, line = net(P, y, calib, PAIRS24 if size == 24 else cs.PAIRS, seed)
            good = cs.line_good(m, line)
            runs[size, seed] = good if size == 24 else wide(good)
            say('%s, %d letters, seed %d: line %.2f, %d numbers' % (way, size, seed, line, cs.numbers_in(m)), flush=True)
    out = {k: {} for k in runs}
    with as_24():
        for (cond, a), (_, b) in zip(cs.conditions(tries, n), cs.conditions(tries2, n, 6)):
            for k, good in runs.items():
                out[k][cond] = cs.tally(cs.marks_of(good, a + b), a + b, cs.FORGIVE_MS)
    return out


def pair_text(cell, a, b):
    return '%s<%s %.1f/%d' % (A24[a][-1].upper(), A24[b][-1].upper(), cell[1][a, b], cell[2][b])


def report(way, raw):
    print('== %s ==' % way)
    first = {c: cs.rates(of_21(v)) for c, v in raw[21, SEEDS[0]].items()}
    cs.show('control, 21 letters without E, G, T tries, seed %d (compare_smarter gave the same)' % SEEDS[0], first)
    for size in (21, 24):
        for seed in SEEDS:
            with as_24():
                cells = {c: cs.rates(v) for c, v in raw[size, seed].items()}
                pair = cs.worst_pair(raw[size, seed])
            least = {k: min((c[k], name) for name, c in cells.items()) for k in ('reject', 'alike', 'worst')}
            fails = sorted({'%s %s' % (k, name) for k in least for name, c in cells.items() if c[k] < cs.MIN_REJECT})
            low = min(A24, key=lambda s: min(1 - v[1][A24.index(s)].sum() / (v[2].sum() - v[2][A24.index(s)]) for v in raw[size, seed].values()))
            print('%s %d letters seed %d, all 24 signed: plain right %.1f, wrong refused %.2f, alike %.2f; least over conditions: %s '
                  '(letter %s); worst pair %s%s' % ('PASS' if not fails else 'no  ', size, seed,
                  100 * float(np.mean(raw[size, seed]['plain'][0][AT] / np.maximum(raw[size, seed]['plain'][2][AT], 1))),
                  100 * cells['plain']['reject'], 100 * cells['plain']['alike'],
                  ', '.join('%s %.1f (%s)' % (k, 100 * v, c) for k, (v, c) in least.items()), low[-1].upper(), pair,
                  '; %d under the gate, first %s' % (len(fails), fails[0]) if fails else ''), flush=True)
    mean = {size: tuple(x / len(SEEDS) for x in added([raw[size, s]['plain'] for s in SEEDS])) for size in (21, 24)}
    total = raw[21, SEEDS[0]]['plain'][2]
    for size in mean:
        mean[size] = (*mean[size][:2], total)
    print('letters, plain, mean of %d seeds: right 21 > 24 of tries, wrong let in 21 > 24' % len(SEEDS))
    print('  ' + '; '.join('%s %.1f > %.1f /%d, %.1f > %.1f' % (s[-1].upper(), mean[21][0][a], mean[24][0][a], total[a], mean[21][1][a].sum(),
                                                             mean[24][1][a].sum()) for a, s in enumerate(A24)))
    for size in mean:
        rows = sorted(zip(*np.nonzero(mean[size][1][:, :-1] >= 0.4)), key=lambda p: -mean[size][1][p])
        print('  %d letters, wrong letters let in (asked<signed): %s' % (size, ', '.join(pair_text(mean[size], a, b) for a, b in rows) or 'none'))
        print('  %d letters, J or Z take let in: %s' % (size, ', '.join('%s %.1f' % (A24[a][-1].upper(), mean[size][1][a, -1])
                                                                       for a in np.flatnonzero(mean[size][1][:, -1])) or 'none'))


def compare(ways, old, new, n):
    done = {way: judged(way, old, new, n) for way in ways}
    for way in ways:
        report(way, done[way])
    if 'K->D' in done:
        lost = [A24[a][-1].upper() for a in AT if sum(done['K->D'][21, s]['plain'][0][a] > done['K->D'][24, s]['plain'][0][a] for s in SEEDS) >= LOST_SEEDS]
        print('BAR 2, K->D: present letters lost in %d or more seeds: %s' % (LOST_SEEDS, ', '.join(lost) or 'none'))
    for name, some in (('D->K and the three sets', [w for w in ways if w == 'D->K' or w.startswith('set')]), ('both sources', [w for w in ways if w in BOTH])):
        if some:
            for cond in ('plain', 'weak phone', 'every condition'):
                conds = list(done[some[0]][21, SEEDS[0]]) if cond == 'every condition' else [cond]
                cells = [[added([done[w][size, s][c] for w in some for c in conds]) for s in SEEDS] for size in (21, 24)]
                print('BAR 2, %s, %s: clearly worse: %s' % (name, cond, ', '.join(clearly_worse(*cells)) or 'none'))


def main(argv):
    ways = argv[2:]
    if not ways or not set(ways) <= set(cs.WAYS + BOTH):
        print(__doc__.split('\n\n')[1])
        return 2
    n = load_numbers()
    try:
        old, new = cs.load(argv[0], argv[1], n), load_new(argv[0], n)
    except (OSError, ValueError, RecursionError, KeyError, TypeError) as e:
        print('FAIL %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        return 1
    print('E, G, T: %d stills (%s), %d Drive takes, %d made tries' % (len(new['kP']), ', '.join('%s %s' % (s[-1].upper(), '+'.join(
        str(((new['ky'] == c) & (new['kset'] == q)).sum()) for q in cs.SETS)) for c, s in enumerate(NEW)), len(new['drive']), len(new['stills'])))
    compare(ways, old, new, n)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
