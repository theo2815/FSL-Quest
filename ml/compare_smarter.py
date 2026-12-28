"""Compare smarter checkers with the shipped one, the test person always unseen (SC-SMARTER-1; FR-41, FR-47, FR-49, NFR-07,
NFR-10, NFR-11). Local, offline development only: it writes no file, and no judge or shared model changes.

Usage: python -X utf8 ml/compare_smarter.py <manifest.json> <build folder> <way>...   (numpy, from ml/requirements.txt)
  e.g. ml/data/os2c/manifest.json ml/data/os2c/checker "K->D" "D->K" "set named" "set number" "set image"
  then the last step for one candidate: ... last net/palm/variants/forgiving

Sources and their gate: compare_field.load_sources (OS-2c only). E, G and T are dropped here on both sides, as examples and
as wrong tries. K->D learns from the Kaggle stills and judges whole Drive takes (J and Z takes are wrong tries only). D->K
learns from the Drive takes and judges made tries: STILLS stills of each capture set and letter, each held for 5 s at 30
frames a second with small made shaking (a still has no time of its own, so this is a shape test, not a hold test).
Pass lines never see the test person. K->D: the Kaggle stills come in three capture sets (by file name); each set is scored
by a model of the other two. D->K: the second half of each Drive take is scored by a model of the first half. One line for
all letters: the lowest, from 0.5 up, that keeps false accepts under ALIKE_FA on look-alike pairs and ANY_FA on all pairs,
frame by frame. The 0.5 floor and the variants' noise range came after a first run (D->K has one take a letter, so its own
line fell to the lowest value). in_shape's 'further away' and the 5 s of a made try came after the second. No other setting
changed after a score was seen.
A third way holds out each capture set: it learns from the other two and judges made tries of the third. The sets differ in
place, light and camera; whether they are different people is not known, so this is extra evidence, not a third person.
Shipped: the version 2 checker that was in the apps when this was compared: raw numbers without depth, nearest example, a
cutoff and a gap per letter (compare_field.thresholds' shares), a 1000 ms strict hold. 'shipped file' is
shared/models/checker.json itself. Since SC-SMARTER-2d that is the pick, a version 3 net taught on both sources; version 2 had
its cutoffs set on the Drive person. So its K->D row is NOT an unseen score; 'shipped recipe' is the version 2 recipe with
them set on the training person and is the fair comparison. In the capture set way the recipe sets them on the Drive person,
exactly as the version 2 file was made: the nearest copy of how that file does on hands it never saw. D->K has one take a
letter, so there the recipe's cutoffs come from the same take and accept almost nothing: beating it on that way says nothing.
A row gives the recipe with the forgiving hold too, so what the hold alone brings is not counted for a candidate.
Candidates: features raw (63, depth weight 0), palm (compare_field aligned+palm, depth 0, so which side the
palm shows, not how far it leans), shape (15 joint angles, 5 tip
distances, 12 thumb tip to finger touch distances, 3 gaps between neighbour tips, palm direction), both (raw + shape); trained
plain or with made variants of the training hands; matcher 1nn (score rival / (own + rival), and a cutoff), logistic, net
(one hidden layer), the last two one-vs-rest; hold strict or forgiving.
A wrong try can be accepted by one letter at most, so 'reject' over all pairs is high for any checker; 'alike' (the look-alike
pairs of GROUPS) is the harder number, and the gate asks MIN_REJECT of both and of every single letter ('worst').
One pair alone is not gated: the floor for it was first asked for after the scores were seen, and the best candidates miss it
(asked U, signed R). So every PASS line names its worst pair, over all letters: read it before you trust a PASS.
Limits: K->D is one try a letter, so one try is 5 points. in_shape leaves the hand's numbers as they were, so it only tests
which frames count as usable; a made try is 30 frames a second before at_rate, so its 'fps 30' is nearer 25. The turns to 20
degrees and the noise are inside what the variants teach; the turns of 30 are not.
Only counts are printed: no file name, point or per-frame score. A letter's K->D row is one person's try: keep it private.
"""
import math
import re
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare_field as cf  # noqa: E402
from build_checker import FLAGGED, GAP_SHARE, HOLD_CAP_MS, LETTERS, MOVE_SIGNS, PASS_ROOM, PASS_SHARE, quantile  # noqa: E402
from features import main_hand  # noqa: E402
from evaluate_field import read_json  # noqa: E402
from judge import load_numbers  # noqa: E402

HELD_OUT = FLAGGED  # E, G and T: no example, no try
ASKED = [s for s in LETTERS if s not in MOVE_SIGNS and s not in HELD_OUT]
GROUPS = [['sign-' + c for c in g] for g in ('asmn', 'uvrk', 'hpq', 'co')]  # RG-4's groups without E, G and T
PAIRS = [(ASKED.index(a), ASKED.index(b)) for g in GROUPS for a in g for b in g if a != b]  # (asked, signed)
FEATURES, MATCHERS = ('raw', 'palm', 'shape', 'both'), ('1nn', 'logistic', 'net')
SETS = ('named', 'number', 'image')  # the Kaggle capture sets
WAYS = ('K->D', 'D->K') + tuple('set ' + q for q in SETS)
LINES = np.round(np.arange(0.5, 1.0, 0.01), 2)
ALIKE_FA, ANY_FA, MIN_REJECT, MAX_DROP = 0.02, 0.01, 0.95, 0.10
HOLD_MS, FORGIVE_MS, MIN_GOOD, GOOD_SHARE = HOLD_CAP_MS, 250, 5, 0.75
TURN, LEAN, SIDE, LENGTH, WIDTH, NOISE = 20, 20, 25, 0.12, 0.12, 0.04  # the variants' largest change (degrees, shares)
COPIES = {'1nn': 3, 'logistic': 8, 'net': 8}  # variants of a training hand; a nearest example must carry them in its file
HIDDEN, EPOCHS, BATCH, RATE, DECAY = 48, 12, 256, 0.003, 1e-4
STILLS = 10


# ---- hands ----

def renormalised(P):
    """Wrist at 0 and wrist to middle knuckle 1 in the picture, as features.frame_features."""
    P = P - P[:, :1]
    return P / np.maximum(np.hypot(P[:, 9, 0], P[:, 9, 1]), 1e-6)[:, None, None]


def spin(P, deg, i, j):
    """Each hand turned by its degrees in the plane of axes i and j (0, 1 is the picture)."""
    a = np.radians(np.broadcast_to(deg, len(P)))[:, None]
    out = P.copy()
    out[:, :, i] = P[:, :, i] * np.cos(a) - P[:, :, j] * np.sin(a)
    out[:, :, j] = P[:, :, i] * np.sin(a) + P[:, :, j] * np.cos(a)
    return out


def turned(P, deg):
    return spin(P, deg, 0, 1)


def variants(P, k, seed):
    """k made copies of each hand (all hands once, then again): finger lengths and hand width, then a turn to the side and a
    lean in 3D, a turn in the picture and point noise. Size and left or right need none: frame_features divides the size out
    and mirrors a left hand, so such a copy would be the same 63 numbers."""
    r = np.random.default_rng(seed)
    P = np.tile(P, (k, 1, 1))
    n = len(P)
    out = P.copy()
    for ch in cf.CHAINS:
        grow = 1 + r.uniform(-LENGTH, LENGTH, n)[:, None]
        for a, b in zip(ch[1:], ch[2:]):
            out[:, b] = out[:, a] + (P[:, b] - P[:, a]) * grow
    across = cf.unit(P[:, 5] - P[:, 17])  # the hand's own width: pinky knuckle to index knuckle
    out += ((out * across[:, None]).sum(2) * r.uniform(-WIDTH, WIDTH, n)[:, None])[:, :, None] * across[:, None]
    out = spin(out, r.uniform(-SIDE, SIDE, n), 0, 2)
    out = spin(out, r.uniform(-LEAN, LEAN, n), 1, 2)
    out = turned(out, r.uniform(-TURN, TURN, n))
    return renormalised(renormalised(out) + r.normal(0, 1, out.shape) * r.uniform(0, NOISE, n)[:, None, None])


def featurize(P, feat):
    if feat in ('raw', 'both'):
        raw = P[:, 1:, :2].reshape(len(P), -1)  # depth weight 0: x and y only; the wrist is always 0
        if feat == 'raw':
            return raw
    if feat == 'palm':
        return cf.featurize(P, 'aligned+palm', 0)
    scale = np.maximum(np.linalg.norm(P[:, 9], axis=1), 1e-6)[:, None]

    def far(a, b):
        return np.linalg.norm(P[:, a] - P[:, b], axis=2) / scale
    touch = far([4] * 12, [8, 12, 16, 20, 6, 10, 14, 18, 5, 9, 13, 17])
    X = np.hstack([cf.joints(P), touch, far([8, 12, 16], [12, 16, 20]), cf.palm_direction(P)])
    return np.hstack([raw, X]) if feat == 'both' else X


# ---- models ----

def train(matcher, feat, made, P, y, seed=11, C=None, scale=None, twice=()):
    """A model of the training hands P with letters y (0..C-1; for a net also C, none of them). Only P gets variants. scale: the
    (mean, spread) to use in place of its own; twice: (asked, signed) letters whose mix-up counts double."""
    if made:
        k = COPIES[matcher]
        P, y = np.concatenate([P, variants(P, k, seed)]), np.tile(y, k + 1)
    X = featurize(P, feat)
    (mean, std), C = scale or (X.mean(0), np.maximum(X.std(0), 1e-6)), C or int(y.max()) + 1
    Z = (X - mean) / std
    m = {'matcher': matcher, 'feat': feat, 'mean': mean, 'std': std, 'C': C}
    if matcher == '1nn':
        order = np.argsort(y, kind='stable')
        return dict(m, Z=Z[order].astype(np.float32), y=y[order], cutoff=np.inf)
    r = np.random.default_rng(seed)
    sizes = [Z.shape[1], C] if matcher == 'logistic' else [Z.shape[1], HIDDEN, C]
    W = [r.normal(0, math.sqrt(1 / a), (a, b)) for a, b in zip(sizes, sizes[1:])] + [np.zeros(b) for b in sizes[1:]]
    L, Y = len(sizes) - 1, np.eye(C + 1)[y][:, :C]
    w = (len(y) / C / np.maximum(np.bincount(y, minlength=C + 1), 1))[y][:, None]  # every letter counts the same
    if twice:
        w = np.repeat(w, C, 1)
        for asked, signed in twice:
            w[y == signed, asked] *= 2
    M, V, step = [np.zeros_like(p) for p in W], [np.zeros_like(p) for p in W], 0
    steps = max(EPOCHS * math.ceil(len(Z) / BATCH), 600)
    while step < steps:
        order = r.permutation(len(Z))
        for i in range(0, len(Z), BATCH):
            q = order[i:i + BATCH]
            H = [Z[q]]
            for a in range(L - 1):
                H.append(np.maximum(H[-1] @ W[a] + W[L + a], 0))
            d = (cf.sigmoid(H[-1] @ W[L - 1] + W[2 * L - 1]) - Y[q]) * w[q] / len(q)
            G = [None] * (2 * L)
            for a in reversed(range(L)):
                G[a], G[L + a] = H[a].T @ d + DECAY * W[a], d.sum(0)
                if a:
                    d = (d @ W[a].T) * (H[a] > 0)
            step += 1
            rate = RATE * 0.5 * (1 + math.cos(math.pi * min(step / steps, 1)))
            for p, g, mo, ve in zip(W, G, M, V):  # Adam
                mo += 0.1 * (g - mo)
                ve += 0.001 * (g * g - ve)
                p -= rate * mo / (1 - 0.9 ** step) / (np.sqrt(ve / (1 - 0.999 ** step)) + 1e-8)
    return dict(m, W=W, L=L)


def distances(m, P):
    """(frames, letters): the distance to each letter's nearest example."""
    X = ((featurize(P, m['feat']) - m['mean']) / m['std']).astype(np.float32)
    starts, r2 = np.searchsorted(m['y'], np.arange(m['C'] + 1)), (m['Z'] ** 2).sum(1)
    out = np.full((len(X), m['C']), np.inf)  # a letter with no example is infinitely far
    for i in range(0, len(X), 1024):
        q = X[i:i + 1024]
        D = (q ** 2).sum(1)[:, None] + r2[None] - 2 * q @ m['Z'].T
        for c in np.unique(m['y']):
            out[i:i + 1024, c] = D[:, starts[c]:starts[c + 1]].min(1)
    return np.sqrt(np.maximum(out, 0))


def score(m, P):
    """(frames, letters), 0 to 1, higher is better."""
    if m['matcher'] == '1nn':
        D = distances(m, P)
        two = np.sort(D, axis=1)[:, :2]
        rival = np.where(D == two[:, :1], two[:, 1:], two[:, :1])
        return np.where(D <= m['cutoff'], rival / np.maximum(D + rival, 1e-9), 0)
    H = (featurize(P, m['feat']) - m['mean']) / m['std']
    for a in range(m['L'] - 1):
        H = np.maximum(H @ m['W'][a] + m['W'][m['L'] + a], 0)
    return cf.sigmoid(H @ m['W'][m['L'] - 1] + m['W'][2 * m['L'] - 1])


def line(S, y, pairs):
    """The lowest line whose false accepts (best letter and at least the line) stay under both targets."""
    best, top, C = S.argmax(1), S.max(1), S.shape[1]
    count = np.maximum(np.bincount(y, minlength=C), 1)
    for t in LINES:
        fa = np.zeros((C, C))
        np.add.at(fa, (best[top >= t], y[top >= t]), 1)
        fa /= count
        np.fill_diagonal(fa, 0)
        if fa.sum() / (C * (C - 1)) <= ANY_FA and np.mean([fa[p] for p in pairs]) <= ALIKE_FA:
            return float(t)
    return 1.01  # nothing passes


# ---- takes and devices ----

def take_of(frames, n):
    a = cf.take_arrays(frames, n)
    return {'t': np.array([f['t'] for f in frames], dtype=float), 'ok': a['ok'], 'P': a['P']}


def picked(take, idx, t=None):
    """The take's frames idx, at their own times or at t."""
    row = np.cumsum(take['ok']) - 1
    ok = take['ok'][idx]
    return {'t': take['t'][idx] if t is None else t, 'ok': ok, 'P': take['P'][row[idx][ok]]}


def at_rate(take, fps, r):
    """The take as a camera of fps with uneven gaps (each 0.5 to 1.5 of the mean) sees it: real frames only, none twice."""
    end = take['t'][-1] - take['t'][0]
    t = take['t'][0] + np.cumsum(r.uniform(0.5, 1.5, int(2 * end * fps / 1000) + 2) * 1000 / fps)
    idx = np.unique(np.searchsorted(take['t'], t[t <= take['t'][-1]]))
    return picked(take, idx)


def dropped(take, share, r):
    """The take with a share of its frames showing no hand."""
    lost = take['ok'] & (r.random(len(take['ok'])) < share)
    return {'t': take['t'], 'ok': take['ok'] & ~lost, 'P': take['P'][~lost[take['ok']]]}


def noisy(take, sd, r):
    return dict(take, P=renormalised(take['P'] + r.normal(0, sd, take['P'].shape)))


def in_shape(frames, aspect):
    """The same hands in a picture of another shape, moved to its middle, and further away when they would not fit it (a
    learner told 'partly out' moves back)."""
    out = []
    for f in frames:
        k, h = f.get('aspect', 1) / aspect, main_hand(f)
        if not h:
            out.append(dict(f, aspect=aspect, hands=[]))
            continue
        lo, hi = np.min(h['points'], axis=0), np.max(h['points'], axis=0)
        mid, fit = (lo + hi) / 2, min(1, 0.9 / max((hi[0] - lo[0]) * k, hi[1] - lo[1]))
        out.append(dict(f, aspect=aspect, hands=[dict(h, points=[
            [0.5 + (x - mid[0]) * k * fit, 0.5 + (y - mid[1]) * fit, z * k * fit] for x, y, z in h['points']])]))
    return out


def held(t, good, forgive=0):
    """True when good frames hold for HOLD_MS. forgive 0 is the judge's rule: any bad frame ends the run. Else a run lives on
    while no two good frames are more than forgive ms apart, and passes with MIN_GOOD good frames that are GOOD_SHARE of
    all its frames."""
    start = last = None
    n_good = n_all = 0
    for ti, g in zip(t.tolist(), good.tolist()):
        if start is not None and (ti - last > forgive if forgive else not g):
            start = None
        if not g:
            n_all += 1
            continue
        if start is None:
            start, n_good, n_all = ti, 0, 0
        n_good, n_all, last = n_good + 1, n_all + 1, ti
        if ti - start >= HOLD_MS and (not forgive or n_good >= MIN_GOOD and n_good >= GOOD_SHARE * n_all):
            return True
    return False


def conditions(raw, n, seed=5):
    """(name, [(signed letter, take)]) of the test tries, one condition in memory at a time: plain, the devices, the turns."""
    r = np.random.default_rng(seed)
    plain = [(s, take_of(f, n)) for s, f in raw]
    at30 = [(s, at_rate(t, 30, r)) for s, t in plain]
    yield 'plain', plain
    for fps in (10, 15, 24, 30):
        yield 'fps %d' % fps, [(s, at_rate(t, fps, r)) for s, t in plain]
    yield 'drop 10%', [(s, dropped(t, 0.1, r)) for s, t in at30]
    for name, a in (('4:3', 4 / 3), ('16:9', 16 / 9), ('3:4', 3 / 4), ('9:16', 9 / 16)):
        yield 'shape ' + name, [(s, at_rate(take_of(in_shape(f, a), n), 30, r)) for s, f in raw]
    for sd in (0.02, 0.04):
        yield 'noise %d%%' % (100 * sd), [(s, noisy(t, sd, r)) for s, t in at30]
    yield 'weak phone', [(s, noisy(dropped(at_rate(take_of(in_shape(f, 9 / 16), n), 10, r), 0.1, r), 0.04, r)) for s, f in raw]
    for deg in (10, 15, 20, 30):
        for way in (-1, 1):
            yield 'turn %+d' % (way * deg), [(s, dict(t, P=turned(t['P'], way * deg))) for s, t in at30]


# ---- the comparison ----

def capture_set(group):
    name = group.split('/')[1]
    return 'image' if name.startswith('Image') else 'named' if re.match(r'[A-Za-z]_?\d', name) else 'number'


def kaggle_sets(manifest, build):
    """The capture set of each fit take per sign, in load_sources' order."""
    folder, build, out = Path(manifest).resolve().parent, Path(build).resolve(), {}
    for r in read_json(Path(manifest)):
        ref = r.get('recordingRef')
        if r.get('split') == 'fit' and r.get('intent') == 'correct' and 'formCheck' not in r and isinstance(ref, str) \
                and (folder / ref).resolve().is_relative_to(build):
            out.setdefault(r['performedSign'], []).append(capture_set(r['sourceGroup']))
    return out


def made_try(frame, r):
    """A still held for 5 s, about a Drive take, at 30 frames a second, each point slowly shaking by about 0.001 of the
    picture's height."""
    h, a = main_hand(frame), frame.get('aspect', 1)
    pts, shake, out = np.array(h['points']), np.zeros((21, 3)), []
    for i in range(150):
        shake = 0.9 * shake + r.normal(0, 0.0005, (21, 3))
        out.append(dict(frame, t=i * 1000 / 30, hands=[dict(h, points=(pts + shake / [a, 1, a]).tolist())]))
    return out


def tally(marks, tries, hold):
    """Accepts of right tries per letter, and matched (asked, signed) counts."""
    right, wrong, total = np.zeros(len(ASKED)), np.zeros((len(ASKED), len(ASKED) + 1)), np.zeros(len(ASKED) + 1)
    for (s, take), good in zip(tries, marks):
        c = ASKED.index(s) if s in ASKED else len(ASKED)  # J and Z share the last column
        total[c] += 1
        for a in np.flatnonzero(good.any(0)):
            if held(take['t'], good[:, a], hold):
                if a == c:
                    right[a] += 1
                else:
                    wrong[a, c] += 1
    return right, wrong, total


def rates(cell):
    """Macro rates, each letter (or pair) with a try counting the same: accept, reject over all wrong tries, alike, and the
    letter that refuses the fewest wrong tries."""
    right, wrong, total = cell
    seen = total[:-1] > 0
    refused = np.array([1 - wrong[a].sum() / (total.sum() - total[a]) for a in range(len(ASKED))])
    return {'accept': float((right[seen] / total[:-1][seen]).mean()), 'reject': float(refused.mean()), 'worst': float(refused.min()),
            'alike': 1 - float(np.mean([wrong[a, b] / total[b] for a, b in PAIRS if total[b]]))}


def worst_pair(tallies):
    """The one wrong letter let in most often under any condition, over all letters and not only GROUPS, as text."""
    share, text = 0, 'none'
    for cond, (_, wrong, total) in tallies.items():
        for a, b in zip(*np.nonzero(wrong[:, :len(ASKED)])):
            if wrong[a, b] / total[b] > share:
                share = wrong[a, b] / total[b]
                text = 'asked %s signed %s %d/%d (%s)' % (ASKED[a][-1].upper(), ASKED[b][-1].upper(), wrong[a, b], total[b], cond)
    return text


def base_of(name, cells):
    """The shipped recipe with the same hold, so a candidate gets no credit for the hold alone."""
    return cells['shipped recipe, forgiving hold' if name.endswith('/forgiving') else 'shipped recipe']


def marks_of(good_of, tries):
    """Per try, (all frames, letters) of good marks; a frame with no usable hand is good for none."""
    G, out, i = good_of(np.concatenate([t['P'] for _, t in tries])), [], 0
    for _, t in tries:
        k = int(t['ok'].sum())
        g = np.zeros((len(t['ok']), len(ASKED)), dtype=bool)
        g[t['ok']] = G[i:i + k]
        out.append(g)
        i += k
    return out


def faults(cells, base):
    """Why this candidate is no pick: [] when it refuses enough and beats the shipped recipe under every condition, and no
    device takes more than MAX_DROP off its plain accept."""
    out = []
    for name, c in cells.items():
        out += ['%s: %s %.1f%%' % (name, k, 100 * c[k]) for k in ('reject', 'alike', 'worst') if c[k] < MIN_REJECT]
        if c['accept'] < base[name]['accept']:
            out.append('%s: accepts less than shipped' % name)
        if not name.startswith('turn') and c['accept'] < cells['plain']['accept'] - MAX_DROP:
            out.append('%s: accept falls to %d%%' % (name, 100 * c['accept']))
    if cells['plain']['accept'] <= base['plain']['accept']:
        out.append('no better than shipped')
    return out


def shipped(P, y, calib, other=None):
    """The shipped recipe on training hands: raw/z0/1nn, a cutoff and a gap per letter from held-out training hands, or
    from another person's (hands, letters), as the shipped file."""
    parts = [(distances(train('1nn', 'raw', False, P[~q], y[~q], C=len(ASKED)), P[k]), y[k])
             for q, k in ((q, q & np.isin(y, y[~q])) for q in calib)] if other is None else \
        [(distances(train('1nn', 'raw', False, P, y), other[0]), other[1])]
    D, yc = np.concatenate([p[0] for p in parts]), np.concatenate([p[1] for p in parts])
    lines = []
    for c in range(len(ASKED)):
        own = D[yc == c, c]
        margin = np.delete(D[yc == c], c, axis=1).min(1) - own
        lines.append((PASS_ROOM * quantile(own.tolist(), PASS_SHARE), GAP_SHARE * float(np.median(margin))))
    return train('1nn', 'raw', False, P, y), lines


def shipped_good(m, lines):
    def good(P):
        D = distances(m, P)
        out = np.zeros(D.shape, dtype=bool)
        for c, (cutoff, gap) in enumerate(lines):
            if gap > 0:  # else the letter is left out, as RG-4
                out[:, c] = (D[:, c] <= cutoff) & (np.delete(D, c, axis=1).min(1) - D[:, c] >= gap)
        return out
    return good


def fitted(matcher, feat, made, P, y, calib, pairs=PAIRS):
    """The candidate trained on every training hand, and its line from training hands each scored by a model without them."""
    parts = []
    for q in calib:
        m = train(matcher, feat, made, P[~q], y[~q], C=int(y.max()) + 1)
        q = q & np.isin(y, y[~q])  # a letter that part never shows (the image set has no Q) says nothing about the line
        Q, yq = np.concatenate([P[q], variants(P[q], 1, 23)]), np.tile(y[q], 2)  # training hands: the line must stand a turn too
        if matcher == '1nn':
            D = distances(m, Q)
            parts.append((D, yq))
        else:
            parts.append((score(m, Q), yq))
    S, yc = np.concatenate([p[0] for p in parts]), np.concatenate([p[1] for p in parts])
    m = train(matcher, feat, made, P, y)
    if matcher == '1nn':
        m['cutoff'] = PASS_ROOM * quantile(S[np.arange(len(yc)), yc].tolist(), PASS_SHARE)
        two = np.sort(S, axis=1)[:, :2]
        rival = np.where(S == two[:, :1], two[:, 1:], two[:, :1])
        S = np.where(S <= m['cutoff'], rival / np.maximum(S + rival, 1e-9), 0)
    return m, line(S, yc, pairs)


def line_good(m, t):
    def good(P):
        S = score(m, P)
        return (S >= t) & (S == S.max(1, keepdims=True))
    return good


def strange(matcher, feat, made, hold, P, y, calib, tries):
    """(accepted, tries): each letter in turn taken out of the training, and its tries asked as every other letter."""
    hit = total = 0
    for x in range(len(ASKED)):
        keep = y != x
        yy = y[keep] - (y[keep] > x)
        pairs = [(a - (a > x), b - (b > x)) for a, b in PAIRS if x not in (a, b)]
        m, t = fitted(matcher, feat, made, P[keep], yy, [q[keep] for q in calib], pairs)
        good = line_good(m, t)
        for s, take in tries:
            if s == ASKED[x]:
                g = np.zeros((len(take['ok']), m['C']), dtype=bool)
                g[take['ok']] = good(take['P'])
                hit += sum(held(take['t'], g[:, a], hold) for a in range(m['C']))
                total += m['C']
    return hit, total


def numbers_in(m):
    """How many numbers the model's file carries."""
    return sum(np.size(m[k]) for k in ('mean', 'std')) + (m['Z'].size if m['matcher'] == '1nn' else sum(w.size for w in m['W']))


def load(manifest, build, n):
    """The training hands of both sources and the test tries: {kP, ky, kset, dP, dy, dhalf, drive, stills}."""
    fit_by, cal_by, _, _ = cf.load_sources(manifest, build)
    sets, r = kaggle_sets(manifest, build), np.random.default_rng(3)
    kP, ky, kset, stills, dP, dy, dhalf = [], [], [], [], [], [], []
    for c, s in enumerate(ASKED):
        for q in SETS:
            mine = [f[0] for f, g in zip(fit_by[s], sets[s]) if g == q]
            take = cf.take_arrays(mine, n)
            kP.append(take['P'])
            ky += [c] * len(take['P'])
            kset += [q] * len(take['P'])
            usable = [f for f, ok in zip(mine, take['ok']) if ok]
            stills += [(s, made_try(usable[i], r), q) for i in sorted(r.permutation(len(usable))[:STILLS])]
    drive = [(s, t) for s in sorted(cal_by) if s not in HELD_OUT for t in cal_by[s]]
    for s, frames in drive:
        if s in ASKED:
            P = take_of(frames, n)['P'][::4]  # 60 a second: neighbours are the same hand
            dP.append(P)
            dy += [ASKED.index(s)] * len(P)
            dhalf += [i >= len(P) / 2 for i in range(len(P))]
    return {'kP': np.concatenate(kP), 'ky': np.array(ky), 'kset': np.array(kset), 'dP': np.concatenate(dP),
            'dy': np.array(dy), 'dhalf': np.array(dhalf), 'drive': drive, 'stills': stills}


def way_of(way, d):
    """(training hands, letters, calibration masks, test tries) of a way; no test hand is in the first three."""
    if way == 'K->D':
        return d['kP'], d['ky'], [d['kset'] == q for q in SETS], d['drive']
    if way == 'D->K':
        return d['dP'], d['dy'], [d['dhalf']], [x[:2] for x in d['stills']]
    q = way.split()[1]
    k = d['kset'] != q
    return d['kP'][k], d['ky'][k], [d['kset'][k] == o for o in SETS if o != q], [x[:2] for x in d['stills'] if x[2] == q]


def both_but(q, d):
    """(training hands, letters, calibration masks) of both sources without capture set q (None: nothing left out)."""
    where, parts = np.concatenate([d['kset'], np.full(len(d['dP']), 'drive')]), (*SETS, 'drive')
    k = where != q
    return (np.concatenate([d['kP'], d['dP']])[k], np.concatenate([d['ky'], d['dy']])[k], [where[k] == o for o in parts if o != q])


def shipped_file():
    """(good-frame test, hold) of shared/models/checker.json, as judge.ts reads it: the net of a version 3 file, or the
    examples of a version 2 file (depth weight 0: x and y only). Of a version 3 hold only forgiveMs is read: the other numbers
    stay the ones of this comparison, and the lead is left out."""
    file = read_json(HERE.parent / 'shared/models/checker.json')
    if file['version'] == 3:
        a, b = file['hidden'], file['output']
        m = {'matcher': 'net', 'feat': 'both', 'mean': np.array(file['mean']), 'std': np.array(file['spread']), 'L': 2,
             'W': [np.array(a['weights']).T, np.array(b['weights']).T, np.array(a['bias']), np.array(b['bias'])]}
        good, at = line_good(m, file['passLine']), [file['letters'].index(s) for s in ASKED]  # it may also hold E, G and T, as rivals
        return lambda P: good(P)[:, at], file['hold']['forgiveMs']
    signs = file['signs']
    xy = [i for i in range(3, 63) if i % 3 < 2]
    std = np.array(signs[ASKED[0]]['spread'])[xy]
    Z = [np.array(signs[s]['examples'])[:, xy] / std for s in ASKED]
    m = {'matcher': '1nn', 'feat': 'raw', 'mean': np.zeros(len(xy)), 'std': std, 'C': len(ASKED),
         'Z': np.concatenate(Z).astype(np.float32), 'y': np.repeat(np.arange(len(ASKED)), [len(z) for z in Z])}
    return shipped_good(m, [(signs[s]['passLine'], signs[s]['gap']) for s in ASKED]), 0


def judge_all(runs, tries, n):
    """{run: {condition: tally}} of [(name, good-frame test, hold)]; runs next to each other may share one test."""
    out = {name: {} for name, _, _ in runs}
    for cond, takes in conditions(tries, n):
        last = marks = None
        for name, good, hold in runs:
            if good is not last:
                marks, last = marks_of(good, takes), good
            out[name][cond] = tally(marks, takes, hold)
    return out


def show(title, cells):
    print(title)
    print('   ' + '; '.join('%s %.0f/%.1f/%.1f' % (c, 100 * v['accept'], 100 * v['reject'], 100 * v['alike']) for c, v in cells.items()),
          flush=True)


def letters(title, cell):
    right, wrong, total = cell
    print('letters %s (right accepted, wrong rejected):' % title)
    print('  ' + '; '.join('%s %d/%d %d/%d' % (s[-1].upper(), right[c], total[c], total.sum() - total[c] - wrong[c].sum(),
                                               total.sum() - total[c]) for c, s in enumerate(ASKED)))
    print('  look-alikes accepted: ' + (', '.join('asked %s signed %s %d/%d' % (ASKED[a][-1].upper(), ASKED[b][-1].upper(), wrong[a, b],
                                                                                 total[b]) for a, b in PAIRS if wrong[a, b]) or 'none'))


def compare(way, d, n):
    """Every candidate of one way beside the shipped checker."""
    P, y, calib, tries = way_of(way, d)
    runs = [('shipped file (Drive person seen)', *shipped_file())] if way == 'K->D' else []
    good = shipped_good(*shipped(P, y, calib, (d['dP'], d['dy']) if way.startswith('set') else None))
    runs += [('shipped recipe', good, 0), ('shipped recipe, forgiving hold', good, FORGIVE_MS)]
    notes = {}
    for ma in MATCHERS:
        for fe in FEATURES:
            for made in (False, True):
                m, t = fitted(ma, fe, made, P, y, calib)
                good, name = line_good(m, t), '%s/%s/%s/' % (ma, fe, 'variants' if made else 'plain')
                for hold in ('strict', 'forgiving'):
                    runs.append((name + hold, good, FORGIVE_MS if hold == 'forgiving' else 0))
                    notes[name + hold] = 'line %.2f, %d numbers' % (t, numbers_in(m))
    raw = judge_all(runs, tries, n)
    cells = {name: {c: rates(v) for c, v in by.items()} for name, by in raw.items()}
    for name in cells:
        show('%s %s %s' % (way, name, notes.get(name, '')), cells[name])
    for name in ('shipped recipe', 'shipped recipe, forgiving hold'):
        print('worst pair %s %s: %s' % (way, name, worst_pair(raw[name])))
    for name in notes:
        why = faults(cells[name], base_of(name, cells))
        print('%s %s %s: worst letter refuses %.1f%%, mean accept %.0f%%, worst pair %s%s' % ('PASS' if not why else 'no  ', way, name,
                                                  100 * min(c['worst'] for c in cells[name].values()),
                                                  100 * np.mean([c['accept'] for c in cells[name].values()]), worst_pair(raw[name]),
                                                  '; %d faults, first: %s' % (len(why), why[0]) if why else ''))
    for name in ['shipped recipe'] + [x for x in notes if x.endswith('variants/forgiving')]:
        letters('%s %s' % (way, name), raw[name]['plain'])


def last_step(name, d, n):
    """Only now are both sources examples, and each capture set is still judged by a model without it."""
    ma, fe, made, hold = name.split('/')
    made, hold = made == 'variants', FORGIVE_MS if hold == 'forgiving' else 0
    P, y, calib, tries = way_of('K->D', d)
    print('strange signs, %s, K->D: %d of %d tries of a letter it never learned accepted'
          % ((name,) + strange(ma, fe, made, hold, P, y, calib, [(s, take_of(f, n)) for s, f in tries])))
    for q in SETS:
        P, y, calib = both_but(q, d)
        good = shipped_good(*shipped(P, y, calib))
        runs = [('shipped recipe', good, 0), ('shipped recipe, forgiving hold', good, FORGIVE_MS),
                (name, line_good(*fitted(ma, fe, made, P, y, calib)), hold)]
        for run, by in judge_all(runs, way_of('set ' + q, d)[3], n).items():
            show('both sources but set %s: %s' % (q, run), {c: rates(v) for c, v in by.items()})
            letters('both sources but set %s: %s' % (q, run), by['plain'])
    m, t = fitted(ma, fe, made, *both_but(None, d))
    print('all of both sources, %s: line %.2f, %d numbers, about %d bytes as text' % (name, t, numbers_in(m), 9 * numbers_in(m)))


def main(argv):
    ways, last = argv[2:], None
    if 'last' in ways[:1]:
        ways, last = [], '/'.join(ways[1:])
    names = ['/'.join((a, b, c, e)) for a in MATCHERS for b in FEATURES for c in ('plain', 'variants') for e in ('strict', 'forgiving')]
    if len(argv) < 3 or not set(ways) <= set(WAYS) or last is not None and last not in names:
        print(__doc__.split('\n\n')[1])
        return 2
    n = load_numbers()
    try:
        d = load(argv[0], argv[1], n)
    except (OSError, ValueError, RecursionError) as e:
        print('FAIL %s' % (e if isinstance(e, ValueError) else type(e).__name__))
        return 1
    print('Kaggle: %d stills, capture sets %s; Drive: %d takes, %d training frames; made tries %d'
          % (len(d['kP']), ', '.join('%s %d' % (q, (d['kset'] == q).sum()) for q in SETS), len(d['drive']), len(d['dP']), len(d['stills'])))
    print('columns: accept / reject / alike, in percent; PASS: reject, alike and every letter at least %d%% and accept not under the shipped '
          'recipe with the same hold, in every condition of that way; a single pair is shown, not gated; a pick passes every way' % (100 * MIN_REJECT))
    for way in ways:
        compare(way, d, n)
    if last:
        last_step(last, d, n)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
