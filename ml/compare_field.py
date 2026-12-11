"""Compare candidate features, matchers and rejection thresholds across signers (RG-4; F-441, F-444; FR-41, FR-47, FR-49,
NFR-07, NFR-10, NFR-11). Local, offline development only; it writes no checker.json.

Usage: python -X utf8 ml/compare_field.py <manifest.json> <build folder> [<candidate>]   (numpy, from ml/requirements.txt)
  e.g. ml/data/os2c/manifest.json ml/data/os2c/checker raw/z0/1nn
  A named candidate (<features>/z<weight>/<matcher>) is the only one judged, and it is frozen whatever the gate says.

Sources: the RG-1 manifest's fit and calibration rows whose recording lies inside the build folder (a row outside it, or
with a formCheck flag, is left out and counted). A test row stops the run: settings are never chosen on the final cohort.
Only the owner and the OS-2c claims load (build_checker.read_recording); the RG-1 integrity check runs on the rows used.
Folds are signer-grouped: K->D fits on the fit signers and judges complete calibration tries; D->K fits on the
calibration signers and names the fit signers' frames (closed set, no thresholds).
Features of a frame's main hand (frame_features: aspect, left hand mirrored, wrist origin, wrist->middle MCP scale), with
z times the z weight first: raw (63); aligned (63, wrist->middle MCP turned to straight up in the picture); bounded (63,
that turn at most BOUND_DEG); aligned+palm (69: aligned, then where the hand points, wrist->middle MCP, and where the palm
faces, index MCP x pinky MCP, as unit 3D vectors in the original frame, 0 when of length 0); joints (20: the three included
angles of each wrist-to-tip chain, atan2(|u x v|, u . v) in [0, pi] so no wrap, pi when a bone has length 0; then the five
tips' distances from the wrist/middle-MCP midpoint over the 3D wrist->middle MCP length); joints+palm (26).
Scales: each feature's mean and spread on the fit rows only; then the depth columns of the coordinate features are
multiplied by the z weight (the scales would cancel a weight given only before them). Matchers: 1nn (class score = nearest example's distance);
3nn (vote of the 3 nearest, a tie goes to the class nearest among them; class score = mean of its 3 nearest);
logistic (one-vs-rest, L2, fixed steps from zero; class score = 1 - p). Lower score is better.
Thresholds per letter on the calibration tries of that letter, with build_checker's rules: cutoff = PASS_ROOM * the
PASS_SHARE quantile of the own score; gap = GAP_SHARE * the median margin to the nearest rival class; holdMs = HOLD_SHARE *
the longest good run, at most HOLD_CAP_MS. A letter whose gap, cutoff or hold is not above 0 is left out (never matched).
A try is matched when good frames (named the letter, score <= cutoff, margin >= gap) run for holdMs; no usable frame is
cantSee, neither accept nor reject (F-449). A left-out letter fails its accept and is left out of the reject rates.
J and Z: kept apart, as path checks (features.py paths): example paths from the fit signers, minMove and the path line
from the calibration signers; tried with their own, backwards, still I or D, and the other move sign.
Only counts leave: no signer, source, take, file name or per-frame score is printed. A row is one letter's tries of the
calibration signers: with one calibration signer it is that person's tries, so keep the output private. The selected candidate's frozen
settings go to rg4-frozen.json (a named candidate: frozen-<features>-z<weight>-<matcher>.json, RG-5) beside the
manifest, only where git ignores it and never over an earlier one; only its SHA-256 is printed. The freeze names the
recording claims it was built from, for build_checker.py's provenance check.
"""
import hashlib
import json
import math
import subprocess
import sys
import time
from collections import Counter
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from build_checker import (GAP_SHARE, HOLD_CAP_MS, HOLD_SHARE, LETTERS, MOVE_SHARE, MOVE_SIGNS, PASS_ROOM,  # noqa: E402
                           PASS_SHARE, longest_run, quantile, read_recording, usable_frames)
from evaluate_field import GATE, MIN_SIGNERS, MIN_TRIES, digest, integrity, read_json  # noqa: E402
from features import frame_features, median, path_distance, path_from_frames, path_length  # noqa: E402
from judge import load_numbers  # noqa: E402

FEATURES = ('raw', 'aligned', 'bounded', 'aligned+palm', 'joints', 'joints+palm')  # simplest first
Z_WEIGHTS = (1, 0, 0.5)  # 1 as today, 0 drops depth, 0.5 a tuned weight
MATCHERS = ('1nn', '3nn', 'logistic')
BOUND_DEG = 15
CHAINS = [(0, 1, 2, 3, 4), (0, 5, 6, 7, 8), (0, 9, 10, 11, 12), (0, 13, 14, 15, 16), (0, 17, 18, 19, 20)]
STEPS, RATE, L2 = 300, 0.5, 1e-3  # logistic
GROUPS = [['sign-' + c for c in g] for g in ('asemnt', 'uvrk', 'ghpq', 'co')]  # the pairs RG-4 must examine
CAPS = (30, 100)  # examples per letter, for the size of a nearest-example model
FEATURE_ORDER = ('frame_features layout: 21 points wrist..pinky tip, each x, y, z. raw, aligned, bounded: 63 in that layout; '
                 'aligned+palm: aligned, then where the hand points (3), where the palm faces (3); joints: 15 angles, '
                 'thumb to pinky chains, each base to tip, then 5 tip distances thumb to pinky; joints+palm: joints, point '
                 '(3), face (3)')


# ---- features ----

def hand_array(frames):
    """(n, 21, 3) of frame_features of the frames that have them."""
    rows = [v for v in map(frame_features, frames) if v is not None]
    return np.array(rows, dtype=float).reshape(len(rows), 21, 3)


def unit(v):
    n = np.linalg.norm(v, axis=-1, keepdims=True)
    return np.divide(v, n, out=np.zeros_like(v), where=n > 0)


def turn_up(P, bound=None):
    phi = np.arctan2(P[:, 9, 0], -P[:, 9, 1])  # 0 when wrist->middle MCP points up in the picture (y down)
    if bound is not None:
        phi = np.clip(phi, -math.radians(bound), math.radians(bound))
    c, s = np.cos(-phi)[:, None], np.sin(-phi)[:, None]
    out = P.copy()
    out[:, :, 0] = P[:, :, 0] * c - P[:, :, 1] * s
    out[:, :, 1] = P[:, :, 0] * s + P[:, :, 1] * c
    return out


def palm_direction(P):
    return np.hstack([unit(P[:, 9]), unit(np.cross(P[:, 5], P[:, 17]))])


def joints(P):
    cols = []
    for ch in CHAINS:
        for a, b, c in zip(ch, ch[1:], ch[2:]):
            u, v = P[:, a] - P[:, b], P[:, c] - P[:, b]
            ang = np.arctan2(np.linalg.norm(np.cross(u, v), axis=1), np.sum(u * v, axis=1))
            ang[(np.linalg.norm(u, axis=1) == 0) | (np.linalg.norm(v, axis=1) == 0)] = math.pi
            cols.append(ang)
    scale = np.linalg.norm(P[:, 9], axis=1)  # > 0: frame_features drops a frame of 2D scale 0
    for tip in (4, 8, 12, 16, 20):
        cols.append(np.linalg.norm(P[:, tip] - P[:, 9] / 2, axis=1) / scale)
    return np.stack(cols, axis=1)


def featurize(P, kind, zw):
    P = P.astype(float).copy()
    P[:, :, 2] *= zw
    if kind == 'raw':
        return P.reshape(len(P), -1)
    X = joints(P) if kind.startswith('joints') else turn_up(P, BOUND_DEG if kind == 'bounded' else None).reshape(len(P), -1)
    return np.hstack([X, palm_direction(P)]) if kind.endswith('+palm') else X


# ---- matchers ----

def sigmoid(x):
    return 1 / (1 + np.exp(-np.clip(x, -30, 30)))


def scaled(m, X):
    return (X - m['mean']) / m['std'] * m['weight']


def fit(kind, zw, matcher, P, labels):
    X = featurize(P, kind, zw)
    mean, std = X.mean(0), X.std(0)
    std[std < 1e-9] = 1
    weight = np.ones(X.shape[1])
    if not kind.startswith('joints'):
        weight[2:63:3] = zw  # the scales divide out a weight given before them, so depth is weighted again after
    classes = sorted(set(labels))
    y = np.array([classes.index(s) for s in labels])
    m = {'kind': kind, 'zw': zw, 'matcher': matcher, 'mean': mean, 'std': std, 'weight': weight, 'classes': classes}
    Z = scaled(m, X)
    if matcher == 'logistic':
        W, b, Y = np.zeros((Z.shape[1], len(classes))), np.zeros(len(classes)), np.eye(len(classes))[y]
        for _ in range(STEPS):
            G = sigmoid(Z @ W + b) - Y
            W -= RATE * (Z.T @ G / len(Z) + L2 * W)
            b -= RATE * G.mean(0)
        m.update(W=W, b=b)
    else:
        order = np.argsort(y, kind='stable')
        m.update(R=Z[order], X=X[order], y=y[order])
    return m


def vote(D, labels, k):
    """Per row, the class with most of the k nearest; a tie goes to the tied class nearest among them."""
    out = []
    for row in D:
        idx = np.argpartition(row, min(k, len(row)) - 1)[:k]
        idx = idx[np.lexsort((idx, row[idx]))]
        counts = Counter(labels[idx].tolist())
        top = max(counts.values())
        out.append(next(lab for lab in labels[idx].tolist() if counts[lab] == top))
    return out


def score(m, P):
    """(bad (n, classes), winner (n,)): each class's score (lower is better) and the named class."""
    X = scaled(m, featurize(P, m['kind'], m['zw']))
    C = len(m['classes'])
    if m['matcher'] == 'logistic':
        S = sigmoid(X @ m['W'] + m['b'])
        return 1 - S, S.argmax(1)
    R, y = m['R'], m['y']
    starts = np.searchsorted(y, np.arange(C + 1))
    bad, win = np.empty((len(X), C)), []
    r2 = (R ** 2).sum(1)
    for i in range(0, len(X), 512):
        q = X[i:i + 512]
        D = np.sqrt(np.maximum((q ** 2).sum(1)[:, None] + r2[None] - 2 * q @ R.T, 0))
        for c in range(C):
            block = D[:, starts[c]:starts[c + 1]]
            k = min(3, block.shape[1]) if m['matcher'] == '3nn' else 1
            bad[i:i + 512, c] = np.partition(block, k - 1, axis=1)[:, :k].mean(1)
        win += vote(D, y, 3) if m['matcher'] == '3nn' else bad[i:i + 512].argmin(1).tolist()
    return bad, np.array(win, dtype=int)


# ---- tries ----

def take_arrays(frames, n):
    usable = {id(f) for f in usable_frames(frames, n)}
    feats = [frame_features(f) if id(f) in usable else None for f in frames]
    ok = np.array([v is not None for v in feats], dtype=bool)
    rows = [v for v in feats if v is not None]
    return {'frames': frames, 'ok': ok, 'P': np.array(rows, dtype=float).reshape(len(rows), 21, 3)}


def scored(m, arr):
    bad, win = score(m, arr['P']) if len(arr['P']) else (np.empty((0, len(m['classes']))), np.empty(0, dtype=int))
    return {'frames': arr['frames'], 'ok': arr['ok'], 'bad': bad, 'win': win}


def own_and_margin(m, letter, sc):
    c = m['classes'].index(letter)
    rival = np.delete(sc['bad'], c, axis=1).min(1) if len(m['classes']) > 1 else np.full(len(sc['bad']), np.inf)
    return sc['bad'][:, c], rival - sc['bad'][:, c], sc['win'] == c


def good_frames(m, letter, sc, cutoff, gap):
    own, margin, named = own_and_margin(m, letter, sc)
    good = named & (own <= cutoff) & (margin >= gap)
    ids, it = set(), iter(good)
    for f, ok in zip(sc['frames'], sc['ok']):
        if ok and next(it):
            ids.add(id(f))
    return ids


def thresholds(m, letter, takes):
    """{cutoff, gap, holdMs} of a letter from its scored calibration takes, or None (left out)."""
    if letter not in m['classes'] or not any(len(sc['bad']) for sc in takes):
        return None
    parts = [own_and_margin(m, letter, sc) for sc in takes]
    own = np.concatenate([p[0] for p in parts])
    margin = np.concatenate([p[1] for p in parts])
    cutoff, gap = PASS_ROOM * quantile(own.tolist(), PASS_SHARE), GAP_SHARE * median(margin.tolist())
    if not (cutoff > 0 and gap > 0):
        return None
    runs = [longest_run(sc['frames'], lambda f, g=good_frames(m, letter, sc, cutoff, gap): id(f) in g) for sc in takes]
    hold = min(HOLD_CAP_MS, HOLD_SHARE * median(runs))
    return {'cutoff': float(cutoff), 'gap': float(gap), 'holdMs': round(hold)} if hold > 0 else None


def calibrate(m, takes_by_letter, n):
    return {s: thresholds(m, s, [scored(m, take_arrays(t, n)) for t in takes]) for s, takes in takes_by_letter.items()}


def judge_scored(m, thr, letter, sc):
    if not sc['ok'].any():
        return 'cant-see'
    if thr is None or letter not in m['classes']:
        return 'not-matched'
    good = good_frames(m, letter, sc, thr['cutoff'], thr['gap'])
    start = None
    for f in sc['frames']:
        if id(f) not in good:
            start = None
            continue
        start = f['t'] if start is None else start
        if f['t'] - start >= thr['holdMs']:
            return 'matched'
    return 'not-matched'


def judge_take(m, thr, letter, arr):
    return judge_scored(m, thr.get(letter), letter, scored(m, arr))


# ---- moves (J, Z) ----

def move_ref(fit_takes, cal_takes, n):
    """A move sign's example paths from the fit signers; minMove and the path line from the calibration signers, with
    build_checker's shares. No line without both."""
    def paths(takes):
        return [p for p in (path_from_frames(usable_frames(t, n)) for t in takes) if p]
    refs, own = paths(fit_takes), paths(cal_takes)
    line = PASS_ROOM * max(min(path_distance(p, q) for q in refs) for p in own) if refs and own else None
    return {'paths': refs, 'line': line, 'minMove': MOVE_SHARE * min(map(path_length, own)) if own else None}


def move_try(ref, frames, n):
    use = usable_frames(frames, n)
    if not use:
        return 'cant-see'
    path = path_from_frames(use)
    if not path or ref['line'] is None:
        return 'not-matched'
    near = min(path_distance(path, q) for q in ref['paths'])
    return 'matched' if path_length(path) >= ref['minMove'] and near <= ref['line'] else 'not-matched'


# ---- sources ----

def load_sources(manifest, build):
    """({sign: [frames]} of the fit rows, {performed: [frames]} of the calibration rows, rows left out). ValueError (with
    no path or name in its text) on a test row, an unapproved claim, an integrity fault or a missing split."""
    folder, build = Path(manifest).resolve().parent, Path(build).resolve()
    if not build.is_relative_to(folder):
        raise ValueError('the build folder is not inside the manifest folder')
    rows = read_json(Path(manifest))
    if not isinstance(rows, list) or not all(isinstance(r, dict) for r in rows):
        raise ValueError('the manifest is not a list of rows')
    if any(r.get('split') == 'test' for r in rows):
        raise ValueError('a test row: settings are never chosen on the final cohort')
    used, frames, skipped, claims = [], [], 0, set()
    for r in rows:
        ref = r.get('recordingRef')
        path = (folder / ref).resolve() if isinstance(ref, str) else None
        if path is None or not path.is_relative_to(build) or 'formCheck' in r:
            skipped += 1
            continue
        try:
            d = read_recording(path)
        except OSError as e:
            raise ValueError('a recording: %s' % type(e).__name__)
        if d['sign'] not in (r.get('requestedSign'), r.get('performedSign')):
            raise ValueError('a recording names another sign than its row')
        if r.get('split') == 'fit' and r.get('intent') != 'correct':
            skipped += 1  # a fit example is a correct try only: its label cannot be checked against its frames
            continue
        used.append(r)
        frames.append(d['frames'])
        claims.add(d['hands'])
    faults = integrity(used, [digest(f) for f in frames])
    if faults:
        raise ValueError('; '.join(faults))
    fit, cal = {}, {}
    for r, f in zip(used, frames):
        (fit if r['split'] == 'fit' else cal).setdefault(r['performedSign'], []).append(f)
    static = [s for s in LETTERS if s not in MOVE_SIGNS]
    if not any(s in fit for s in static) or not any(s in cal for s in static):
        raise ValueError('a fit and a calibration signer, each with a still letter, are both needed')
    return fit, cal, skipped, sorted(claims)


# ---- the comparison ----

def stack(by_sign, n):
    """The static signs' usable frames as (P, labels)."""
    P, labels = [], []
    for s in sorted(by_sign):
        if s in LETTERS and s not in MOVE_SIGNS:
            for t in by_sign[s]:
                a = take_arrays(t, n)['P']
                P.append(a)
                labels += [s] * len(a)
    return (np.concatenate(P) if P else np.empty((0, 21, 3))), labels


def artifact(m, thr):
    """The numbers a shipped model would carry, rounded to 6 places as build_checker; its JSON gives the size and hash."""
    r = (lambda a: np.round(a, 6).tolist())
    out = {'kind': m['kind'], 'zWeight': m['zw'], 'matcher': m['matcher'], 'classes': m['classes'],
           'mean': r(m['mean']), 'std': r(m['std']), 'weight': r(m['weight']), 'thresholds': {s: t for s, t in sorted(thr.items()) if t}}
    if m['matcher'] == 'logistic':
        out.update(W=r(m['W']), b=r(m['b']))
    else:
        out.update(examples=r(m['X']), labels=m['y'].tolist())
    return out


def canonical(a):
    return json.dumps(a, sort_keys=True, separators=(',', ':'))


def k2d(m, cal_arrs):
    """Fit-signer model judged on calibration tries: per (letter, intent) Counter, frame top-1 per letter, thresholds,
    and micro-seconds per frame of scoring."""
    t0 = time.perf_counter()
    sc = {s: [scored(m, a) for a in arrs] for s, arrs in cal_arrs.items()}
    frames = sum(len(x['bad']) for v in sc.values() for x in v)
    us = 1e6 * (time.perf_counter() - t0) / max(frames, 1)
    thr = {s: thresholds(m, s, sc[s]) for s in m['classes'] if s in sc}
    cells, top1 = {}, {}
    for letter in m['classes']:
        for performed, takes in sc.items():
            intent = 'correct' if performed == letter else 'wrong'
            for x in takes:
                cells.setdefault((letter, intent), Counter())[judge_scored(m, thr.get(letter), letter, x)] += 1
                if intent == 'wrong' and judge_scored(m, thr.get(letter), letter, x) == 'matched':
                    cells.setdefault((letter, 'fa'), Counter())[performed] += 1
        if letter in sc:
            wins = np.concatenate([x['win'] for x in sc[letter]])
            top1[letter] = (int((wins == m['classes'].index(letter)).sum()), len(wins))
    return cells, top1, thr, us


def d2k(m, fit_P, fit_labels):
    """Calibration-signer model naming the fit signers' frames: per letter (right, frames) and confusions (asked, named)."""
    _, win = score(m, fit_P)
    named = [m['classes'][i] for i in win]
    top1, conf = {}, Counter()
    for s, w in zip(fit_labels, named):
        k = top1.setdefault(s, [0, 0])
        k[0] += s == w
        k[1] += 1
        conf[(s, w)] += s != w
    return top1, conf


def rate(c, good):
    tries = c['matched'] + c['not-matched'] + c['cant-see']
    return c[good] / tries if tries else None


def judged(letters, intent, thr):
    """A left-out letter fails its accept but is no evidence of a reject: it matches nothing."""
    return [s for s in letters if intent == 'correct' or thr.get(s) is not None]


def macro(cells, letters, intent, thr):
    good = 'matched' if intent == 'correct' else 'not-matched'
    r = [rate(cells[(s, intent)], good) for s in judged(letters, intent, thr) if (s, intent) in cells]
    r = [x for x in r if x is not None]
    return (sum(r) / len(r), len(r)) if r else (None, 0)


def pooled(cells, letters, intent, thr):
    good = 'matched' if intent == 'correct' else 'not-matched'
    c = sum((cells.get((s, intent), Counter()) for s in judged(letters, intent, thr)), Counter())
    return c[good], c['matched'] + c['not-matched'] + c['cant-see']


def wilson(k, n, z=1.96):
    if not n:
        return 0.0, 1.0
    p, d = k / n, 1 + z * z / n
    mid, half = (p + z * z / (2 * n)) / d, z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / d
    return mid - half, mid + half


def macro_top1(top1):
    r = [k / t for k, t in top1.values() if t]
    return sum(r) / len(r) if r else None


def pct(x):
    return '-' if x is None else '%d%%' % int(100 * x)


def frozen_file(name):
    """rg4-frozen.json for the gate's pick; frozen-<features>-z<weight>-<matcher>.json for a named candidate."""
    return 'rg4-frozen.json' if name is None else 'frozen-%s.json' % name.replace('/', '-')


def ignored(path):
    """True when git ignores the path, so a file of signers' numbers cannot be committed to the public repository."""
    try:
        return subprocess.run(['git', 'check-ignore', '-q', path.name], cwd=path.parent, capture_output=True).returncode == 0
    except OSError:
        return False


def main(argv):
    names = ['%s/z%s/%s' % (kind, zw, matcher) for matcher in MATCHERS for kind in FEATURES for zw in Z_WEIGHTS]
    if len(argv) not in (2, 3) or len(argv) == 3 and argv[2] not in names:
        print(__doc__.split('\n\n')[1])
        return 2
    named = argv[2] if len(argv) == 3 else None
    n = load_numbers()
    try:
        fit_by, cal_by, skipped, claims = load_sources(argv[0], argv[1])
    except (OSError, ValueError, RecursionError) as e:
        print('FAIL %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        return 1
    fit_P, fit_labels = stack(fit_by, n)
    cal_P, cal_labels = stack(cal_by, n)
    cal_arrs = {s: [take_arrays(t, n) for t in takes] for s, takes in cal_by.items()}
    fit_moves = {s: fit_by.get(s, []) for s in MOVE_SIGNS}
    fit_count = sum(map(len, fit_by.values()))
    del fit_by  # the static stills now live in fit_P
    print('sources: fit takes %d (frames %d, letters %d), calibration takes %d (frames %d), rows left out %d'
          % (fit_count, len(fit_P), len(set(fit_labels)), sum(map(len, cal_by.values())),
             sum(int(a['ok'].sum()) for v in cal_arrs.values() for a in v), skipped))
    long = sum(t[-1]['t'] - t[0]['t'] > 1000 * n['tryWindowSeconds'] for v in cal_by.values() for t in v if t)
    print('calibration takes longer than one %d s try window: %d' % (n['tryWindowSeconds'], long))
    results = []
    for matcher in MATCHERS:
        for kind in FEATURES:
            for zw in Z_WEIGHTS:
                name = '%s/z%s/%s' % (kind, zw, matcher)
                if named not in (None, name):
                    continue
                m = fit(kind, zw, matcher, fit_P, fit_labels)
                cells, top1, thr, us = k2d(m, cal_arrs)
                rev = d2k(fit(kind, zw, matcher, cal_P, cal_labels), fit_P, fit_labels) if len(cal_P) else ({}, Counter())
                letters = m['classes']
                for (s, intent), c in sorted(cells.items()):
                    if intent != 'fa':
                        print('row K->D %s %s %s tries %d matched %d notMatched %d cantSee %d'
                              % (name, s, intent, sum(c.values()), c['matched'], c['not-matched'], c['cant-see']))
                for s, (k, t) in sorted(rev[0].items()):
                    print('row D->K %s %s frames %d named-right %d' % (name, s, t, k))
                fa = sum(cells.get((x, 'fa'), Counter())[y] for g in GROUPS for x in g for y in g if x != y)
                res = {'name': name, 'm': m, 'thr': thr, 'cells': cells, 'rev': rev, 'letters': letters,
                       'acc': macro(cells, letters, 'correct', thr), 'rej': macro(cells, letters, 'wrong', thr),
                       'pacc': pooled(cells, letters, 'correct', thr), 'prej': pooled(cells, letters, 'wrong', thr),
                       'left': sum(thr.get(s) is None for s in letters), 'fa': fa, 'us': us,
                       'bytes': len(canonical(artifact(m, thr))), 'k2d': macro_top1(top1), 'd2k': macro_top1(rev[0])}
                results.append(res)
                print('candidate %s K->D accept %s (%d/%d) reject %s (%d/%d) left-out %d group-false-accepts %d '
                      'K->D frame top-1 %s D->K frame top-1 %s bytes %d us/frame %.1f'
                      % (name, pct(res['acc'][0]), *res['pacc'], pct(res['rej'][0]), *res['prej'], res['left'], fa,
                         pct(res['k2d']), pct(res['d2k']), res['bytes'], us))
    if named:
        pick = results[0]
        print('pick (named): %s' % named)
    else:
        pick = next((r for r in results if None not in (r['acc'][0], r['rej'][0]) and min(r['acc'][0], r['rej'][0]) >= GATE), None)
        print('pick (simplest meeting %d%% macro accept and reject, K->D): %s' % (100 * GATE, pick['name'] if pick else 'none'))
    if pick:
        lo = [wilson(*pick['pacc']), wilson(*pick['prej'])]
        same = sum(all(wilson(*r[k])[1] >= a and wilson(*r[k])[0] <= b for k, (a, b) in zip(('pacc', 'prej'), lo))
                   for r in results if r is not pick)
        print('pick 95%% intervals: accept %.2f-%.2f reject %.2f-%.2f; candidates the data cannot tell from it: %d of %d'
              % (*lo[0], *lo[1], same, len(results) - 1))
    shown = pick or results[0]  # with no pick, the pairs of the simplest candidate
    print('pairs of %s:' % shown['name'])
    for g in GROUPS:
        for x in g:
            for y in g:
                if x != y and x in shown['letters']:
                    fa = shown['cells'].get((x, 'fa'), Counter())[y]
                    print('pair asked %s signed %s: K->D false accept %d; D->K frames named %s %d'
                          % (x, y, fa, y, shown['rev'][1][(x, y)]))
    if pick:
        if pick['m']['matcher'] != 'logistic':
            for cap in CAPS:
                keep = [i for s in sorted(set(fit_labels)) for i in
                        np.unique(np.linspace(0, fit_labels.count(s) - 1, cap).round().astype(int)) + fit_labels.index(s)]
                m = fit(pick['m']['kind'], pick['m']['zw'], pick['m']['matcher'], fit_P[keep], [fit_labels[i] for i in keep])
                cells, top1, thr, us = k2d(m, cal_arrs)
                print('cap %d per letter: accept %s reject %s K->D frame top-1 %s bytes %d us/frame %.1f'
                      % (cap, pct(macro(cells, m['classes'], 'correct', thr)[0]), pct(macro(cells, m['classes'], 'wrong', thr)[0]),
                         pct(macro_top1(top1)), len(canonical(artifact(m, thr))), us))
    moves = {}
    for s, still, other in (('sign-j', 'sign-i', 'sign-z'), ('sign-z', 'sign-d', 'sign-j')):
        ref = move_ref(fit_moves[s], cal_by.get(s, []), n)
        moves[s] = {'minMove': ref['minMove'], 'line': ref['line'], 'paths': np.round(ref['paths'], 6).tolist()}
        own = cal_by.get(s, [])
        for what, takes in (('correct', own), ('backwards', [t[::-1] for t in own]), ('still ' + still, cal_by.get(still, [])),
                            (other, cal_by.get(other, []))):
            c = Counter(move_try(ref, t, n) for t in takes)
            print('move %s asked, %s: tries %d matched %d notMatched %d cantSee %d'
                  % (s, what, len(takes), c['matched'], c['not-matched'], c['cant-see']))
        if ref['line'] is None:
            print('move %s: insufficient data: fit takes %d, calibration takes %d; no path line, so J/Z stay with the '
                  'current checker' % (s, len(fit_moves[s]), len(own)))
        if ref['minMove'] is not None:  # the half of the minMove check a calibration take alone can show
            still_paths = [path_from_frames(usable_frames(t, n)) for t in cal_by.get(still, [])]
            print('move %s: still %s under minMove (calibration only): %d of %d'
                  % (s, still, sum(path_length(q) < ref['minMove'] for q in still_paths if q), len(still_paths)))
    # this tool never clears a model: development data has no unseen test signer (RG-7 and OS-3 do that)
    print('clearance: none. A release needs %d%% of at least %d tries by %d or more unseen signers (NFR-10, NFR-11); '
          'most calibration tries of one letter: %d; no unseen test signer. Accept is in-sample on the calibration '
          'signers; D->K top-1 is closed-set.' % (100 * GATE, MIN_TRIES, MIN_SIGNERS, max(map(len, cal_by.values()))))
    if pick:
        frozen = {**artifact(pick['m'], pick['thr']), 'moves': moves, 'boundDeg': BOUND_DEG, 'claims': claims,
                  'rules': {'featureOrder': FEATURE_ORDER,
                            'angle': 'atan2(|u x v|, u . v), [0, pi], no wrap', 'zeroBone': 'pi (straight)',
                            'tie': 'nearest tied class among the 3 nearest', 'passShare': PASS_SHARE, 'passRoom': PASS_ROOM,
                            'gapShare': GAP_SHARE, 'holdShare': HOLD_SHARE, 'holdCapMs': HOLD_CAP_MS, 'moveShare': MOVE_SHARE}}
        text = canonical(frozen)
        target = Path(argv[0]).resolve().parent / frozen_file(named)
        if not ignored(target):
            print('frozen settings not written: the manifest folder is not ignored by git')
        else:
            try:
                with open(target, 'x', encoding='utf-8') as fh:  # never over an earlier freeze (or a link at that name)
                    fh.write(text + '\n')
            except FileExistsError:
                print('frozen settings not written: %s exists; move it away to freeze again' % target.name)
        print('frozen settings: sha256 %s, %d bytes' % (hashlib.sha256(text.encode('utf-8')).hexdigest(), len(text)))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
