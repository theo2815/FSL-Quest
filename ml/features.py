"""Features and paths of hand points: a line-by-line copy of web/src/lib/signcheck/judge.ts (its header comment has
the maths), and net_features, the numbers of a version 3 checker. Frames are plain dicts as in the JSON: t, light, aspect (optional), hands (side, points of 21 [x, y, z])."""
import math

PATH_POINTS = 16


def size(h):
    xs = [p[0] for p in h['points']]
    ys = [p[1] for p in h['points']]
    return max(max(xs) - min(xs), max(ys) - min(ys))


def main_hand(f):
    best = None
    for h in f['hands']:
        if best is None or size(h) > size(best):
            best = h
    return best


def scale(h, aspect=1):
    return math.hypot(aspect * (h['points'][9][0] - h['points'][0][0]), h['points'][9][1] - h['points'][0][1])


def frame_features(f):
    h = main_hand(f)
    if h is None:
        return None
    a = f.get('aspect', 1)
    s = scale(h, a)
    if s == 0:
        return None
    x0, y0, z0 = h['points'][0]
    mirror = -1 if h['side'] == 'left' else 1
    return [v for p in h['points'] for v in ((mirror * a * (p[0] - x0)) / s, (p[1] - y0) / s, (a * (p[2] - z0)) / s)]


# The finger chains of net_features, thumb to pinky, and the points its thumb tip is measured to: tips, middle joints, knuckles.
CHAINS = ((0, 1, 2, 3, 4), (0, 5, 6, 7, 8), (0, 9, 10, 11, 12), (0, 13, 14, 15, 16), (0, 17, 18, 19, 20))
TOUCH = (8, 12, 16, 20, 6, 10, 14, 18, 5, 9, 13, 17)


def net_features(f):
    """The 81 numbers a version 3 checker reads, or None as frame_features (SC-SMARTER-2a). With p[0] to p[20] the points
    of frame_features (wrist 0, scale 1, a left hand mirrored), length = 3D length, and size = length(p[9]), in this order:
    40  x, y of p[1] to p[20], point by point (no depth)
    15  the angle at b, in radians, for each a, b, c next to each other in a chain, chain by chain from the base out:
        atan2(length(u x v), u . v) with u = p[a] - p[b], v = p[c] - p[b]; pi when u or v has no length
     5  length(p[tip] - p[9] / 2) / size, for the tips 4, 8, 12, 16, 20
    12  length(p[4] - p[t]) / size, for each t of TOUCH
     3  length(p[a] - p[b]) / size, for the neighbour tips 8-12, 12-16, 16-20
     6  p[9] / size (where the hand points), then p[5] x p[17] / its length (where the palm faces; 0, 0, 0 when that is 0)"""
    v = frame_features(f)
    if v is None:
        return None
    p = [v[i:i + 3] for i in range(0, 63, 3)]

    def sub(a, b):
        return [a[k] - b[k] for k in range(3)]

    def cross(a, b):
        return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]

    def length(a):
        return math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])
    s = length(p[9])  # at least 1: its x and y alone have length 1
    out = [c for q in p[1:] for c in q[:2]]
    for ch in CHAINS:
        for a, b, c in zip(ch, ch[1:], ch[2:]):
            u, w = sub(p[a], p[b]), sub(p[c], p[b])
            dot = u[0] * w[0] + u[1] * w[1] + u[2] * w[2]
            out.append(math.pi if length(u) == 0 or length(w) == 0 else math.atan2(length(cross(u, w)), dot))
    middle = [c / 2 for c in p[9]]
    out += [length(sub(p[tip], middle)) / s for tip in (4, 8, 12, 16, 20)]
    out += [length(sub(p[4], p[t])) / s for t in TOUCH]
    out += [length(sub(p[a], p[b])) / s for a, b in ((8, 12), (12, 16), (16, 20))]
    faces = cross(p[5], p[17])
    n = length(faces)
    return out + [c / s for c in p[9]] + [c / n if n > 0 else 0.0 for c in faces]


def normalize(frames):
    return [v for f in frames for v in (frame_features(f) or [])]


def weights(entry):
    """Each number's factor in a distance: a version 2 entry's (depthWeight on z, 1 on x and y) / spread; None is 1."""
    if 'spread' not in entry:
        return None
    dw = entry.get('depthWeight', 1)
    return [(dw if i % 3 == 2 else 1) / s for i, s in enumerate(entry['spread'])]


def distance(a, b, w=None):
    total = 0.0
    for i in range(len(a)):
        total += ((a[i] - b[i]) * (w[i] if w else 1)) ** 2
    return math.sqrt(total)


def nearest(feats, examples, w=None):
    return min((distance(feats, e, w) for e in examples), default=float('inf'))  # Math.min() of nothing


def median(values):
    v = sorted(values)
    mid = len(v) // 2
    return v[mid] if len(v) % 2 else (v[mid - 1] + v[mid]) / 2


def path_from_frames(frames, point=0):
    """The path of one point of the hand (the wrist, if not said), as judge.ts pathFromFrames."""
    kept = [(h, f.get('aspect', 1)) for f, h in ((f, main_hand(f)) for f in frames)
            if h is not None and scale(h, f.get('aspect', 1)) > 0]
    if len(kept) < 2:
        return []
    m = median([scale(h, a) for h, a in kept])
    x0, y0 = kept[0][1] * kept[0][0]['points'][point][0], kept[0][0]['points'][point][1]
    pts = [[((-1 if h['side'] == 'left' else 1) * (a * h['points'][point][0] - x0)) / m, (h['points'][point][1] - y0) / m] for h, a in kept]
    along = [0.0]
    for i in range(1, len(pts)):
        along.append(along[i - 1] + math.hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1]))
    total = along[-1]
    if total == 0:
        return [[0, 0] for _ in range(PATH_POINTS)]
    out = []
    j = 0
    for k in range(PATH_POINTS):
        target = (total * k) / (PATH_POINTS - 1)
        while j < len(pts) - 2 and along[j + 1] < target:
            j += 1
        seg = along[j + 1] - along[j]
        u = (target - along[j]) / seg if seg > 0 else 0
        out.append([pts[j][0] + u * (pts[j + 1][0] - pts[j][0]), pts[j][1] + u * (pts[j + 1][1] - pts[j][1])])
    return out


def path_length(path):
    total = 0.0
    for i in range(1, len(path)):
        total += math.hypot(path[i][0] - path[i - 1][0], path[i][1] - path[i - 1][1])
    return total


def path_distance(a, b):
    if not a:
        return float('nan')  # judge.ts: 0 / 0
    total = 0.0
    for i in range(len(a)):
        total += math.hypot(a[i][0] - b[i][0], a[i][1] - b[i][1])
    return total / len(a)
