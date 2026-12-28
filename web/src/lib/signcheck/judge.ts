/*
 * The judge: plain maths over hand points (FR-40, FR-49, FR-51, FR-52). The Kotlin and Python judges copy this file
 * line by line, and all three pass the examples of shared/rules/signcheck/ unchanged.
 *
 * Features (normalize, FR-49). Per frame, skip it when it has no hand. The main hand is the one with the larger size
 * (size = the larger of the x range and the y range of its 21 points; the first hand wins a tie). Let v[i] = point[i] -
 * point[0] for i 0 to 20, in x, y and z, with x and z times the frame's aspect (its picture's width / height; 1 when
 * absent), so a hand measures the same in a wide or a tall picture. Let s = the length of v[9] in x and y only (the
 * middle finger's base). Skip the frame when s is 0. Divide every v[i] by s. When the hand's side is left, negate every
 * x. The frame gives the 63 numbers in point order, x then y then z of each point. normalize gives the numbers of the
 * kept frames one after the other (no kept frame gives []). The distance of two 63-number lists is the plain Euclidean
 * distance over their 63 numbers. A version 2 entry (RG-5b) carries spread (63 numbers above 0) and depthWeight: each
 * difference is first multiplied by its weight, w[i] = (i % 3 === 2 ? depthWeight : 1) / spread[i]. The asked entry's
 * weights measure its look-alikes' examples too.
 *
 * Path (pathFromFrames). Across frames that have a main hand with s > 0, collect each frame's wrist position
 * (aspect * point[0].x, point[0].y), scale s, and side. medianScale = the median of those s values. Fewer than 2 such
 * frames give []. Relative to the first wrist (x0, y0): [dx, dy] = [(side left ? -1 : 1) * (x - x0) / medianScale,
 * (y - y0) / medianScale]. Take the cumulative arc length along that polyline; a total of 0 gives 16 copies of [0, 0];
 * otherwise resample linearly at the 16 arc-length fractions k / 15 (k = 0..15). pathLength is the sum of the segment
 * lengths; pathDistance is the mean Euclidean distance over the 16 point pairs.
 *
 * Reasons (FR-51, no try used). A frame is usable when it has a hand, its light is at least tooDarkBelow, every x and y
 * of its main hand lies from edgeMargin to 1 - edgeMargin, and its main hand is near: its size is at least tooFarBelow
 * and its s is above 0 (a hand of s 0 cannot be measured, RG-5). With no usable frame, or fewer than 2 for a move sign
 * (one frame shows no path, RG-5), the answer is cant-see: too-dark when the mean light of all frames is under
 * tooDarkBelow; else no-hand when no frame has a hand (also when there is no frame); else partly-out when at least as
 * many hand frames have a point outside the margin as have a main hand that is not near; else too-far.
 *
 * Every look-alike must have an entry in others, or the judge throws 'no entry for look-alike <id>'.
 *
 * Hold. own = the distance of a frame's 63 numbers to the nearest of entry.examples. A usable frame is good when
 * own <= passLine and, for every look-alike, (its nearest-example distance) - own >= gap. A run is good frames next to
 * each other in the list of all frames (an unusable frame breaks it too); matched when some run lasts t(last) - t(first) >= holdMs. One frame that is not good splits a run.
 * Per frame (F-450, F-461): frameTest marks one frame usable and good, holdStep steps the run by one mark, and
 * answerFromMarks answers from the marks; judge of a hold sign is exactly these three, and the live layer reads them.
 *
 * Move (J, Z). Over the usable frames: bestOwnShape = the smallest own (bestFrame
 * gives it), path = pathFromFrames(usable), len = pathLength(path), ownPath = the smallest pathDistance(path, ref) over
 * entry.pathExamples. A look-alike of kind move with path examples must have (its smallest path distance) - ownPath >=
 * gap; any other look-alike must have (bestFrame's distance to its examples) - bestOwnShape >= gap. Matched only when
 * bestOwnShape <= passLine, len >= minMove, ownPath <= passLine and every look-alike clears the gap. Holding still never
 * passes a moving sign.
 *
 * Hint of a not-matched (FR-52). Hold: slower when some frame was good (a run too short); else light when the mean light
 * of the usable frames is under HINT_MARGIN * tooDarkBelow; else distance. Move: light when that mean light is under
 * HINT_MARGIN * tooDarkBelow; else slower when len < minMove; else distance.
 *
 * Version 3 (SC-SMARTER-2b; shared/rules/signcheck/v3/): one small net for all held letters in place of saved
 * examples (entriesOf). Usable frames, the reasons and the hints are as above; what a good frame is and the hold differ.
 * Features (netFeatures), 81 numbers. p[0] to p[20] are the points of the 63 numbers above, lengths are 3D and size is the
 * length of p[9]; in this order: x, y of p[1] to p[20]; the angle at b for each a, b, c next to each other in a chain, as
 * atan2(length(u x v), u . v) with u = p[a] - p[b] and v = p[c] - p[b], pi when u or v has no length; length(p[tip] -
 * p[9] / 2) / size of the 5 tips; length(p[4] - p[t]) / size for each t of TOUCH; the same for the neighbour tips 8-12,
 * 12-16, 16-20; p[9] / size; and p[5] x p[17] / its length (0, 0, 0 when it has none).
 * Scores (netScores). x = (feature - mean) / spread; unit j = max(0, x . hidden.weights[j] + hidden.bias[j]); letter k =
 * 1 / (1 + exp(-z)), z = units . output.weights[k] + output.bias[k] held to -30 to 30. A usable frame is good when the
 * asked letter's score is at least passLine and no other score is higher.
 * Hold (forgivingStep). A run starts at a good frame and lives while two good frames next to each other are at most
 * forgiveMs apart; a bad frame inside it counts in all. It passes at a good frame at least holdMs after its start, with at
 * least minGood good frames that are at least goodShare of all its frames, and only while the letter leads (SC-STILL-1): over
 * the usable frames of the last leadMs no other letter's mean score is higher, so a flicker of a look-alike never passes.
 * Move of version 3 (moveTest, SC-MOVE-1, SC-MOVE-2). The file's moves part holds the signs that move, each as three strokes
 * (their directions, y down) made one after the other. At a usable frame the usable frames of the last maxMs are read, from the
 * last gap over gapMs on (strokesMade). Their path is the sign's point in palm lengths (the median s), x negated when most of
 * them are a left hand. A step is taken each time the point is at least step away from where the last one ended. When it comes
 * more than restMs after the last one the hand has rested, and the move starts again: only the steps from there on count.
 * A run is a split of the steps from some frame on into stroke 1, 2 and 3: a step gives its own stroke its length along that
 * direction (along), and the run's score that less cost * its length; per stroke the run with the best score is kept (a tie
 * stays in its stroke). j strokes are made when, for the run in stroke j, total = the sum of along is at least
 * minMove * j / 3 and passLine * the run's length, and at most maxMove; the way made since the last rest and before the run is
 * at most maxBefore * the larger of total and minMove (a clear start: a hand that moves about never passes by chance); each of
 * its along is at least its minShare * total and at least minCos * the straight way from that stroke's start to its end; and
 * the mean hand score from its start on is at least handLine (1 / (1 + exp(-z)), z = numbers 41 to 75 scaled as above .
 * hand.weights + hand.bias held to -30 to 30). The third also needs, for strokes 1 and 2 and for 2 and 3, the sine of the
 * angle between them as made, to the side the sign bends to, at least its minBend; and the palm turned over by at least
 * minPalm: palm = the x-y part of (point 5 - wrist) x (point 17 - wrist) in square palm lengths, negated for a left hand, at the
 * end of the last step less at the run's start. The frame is good when all three are made, and one good frame passes the try.
 * The hint is light when dim, as above; else slower when a stroke was made at some frame; else move.
 */
import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import type { CantSeeReason, TryAnswer } from './signchecker.ts';

// shortcut: a first guess, not tuned on live hands; retune it with the other signCheck values from Wave 3's hand-check numbers (S3-31b)
const HINT_MARGIN = 2;
const PATH_POINTS = 16;

export type HandPoint = [number, number, number];
// t in milliseconds; light is the frame's mean brightness 0 to 1; aspect is the picture's width / height (1 when
// absent); points are image coordinates 0 to 1, 21 per hand.
export type HandFrame = { t: number; light: number; aspect?: number; hands: { side: 'left' | 'right'; points: HandPoint[] }[] };
export type SignEntry = {
	kind: 'hold' | 'move';
	passLine: number;
	gap: number;
	holdMs: number;
	lookAlikes: SignId[];
	examples: number[][];
	pathExamples?: number[][][];
	minMove?: number;
	spread?: number[];
	depthWeight?: number;
};
// The hold rule of a version 3 checker: holdMs as before, over a run that forgives short gaps.
export type ForgivingHold = { holdMs: number; forgiveMs: number; minGood: number; goodShare: number; leadMs: number };
export type HoldRule = { holdMs: number } | ForgivingHold;
type Layer = { weights: number[][]; bias: number[] };
// A version 3 checker file. letters names the net's outputs in order.
export type NetChecker = {
	version: 3;
	letters: SignId[];
	mean: number[];
	spread: number[];
	hidden: Layer;
	output: Layer;
	passLine: number;
	hold: ForgivingHold;
	moves?: MoveRule & { signs: NetMove[] };
};
type MoveRule = { maxMs: number; gapMs: number; step: number; cost: number; restMs: number; minMove: number; maxMove: number; maxBefore: number; handLine: number };
// A sign that moves: the point of the hand whose path is read, the three strokes it makes, and its lines.
export type NetMove = {
	sign: SignId;
	point: number;
	strokes: number[][];
	passLine: number;
	minShare: number[];
	minCos: number;
	minBend: number[];
	minPalm: number;
	hand: { weights: number[]; bias: number };
};
// One letter of a version 3 checker: the net it shares with the others, and its place in the scores.
export type NetEntry = { kind: 'hold'; net: NetChecker; at: number };
// One moving sign of it. Its kind is hold because its frames are marked one by one, as a hold's are.
export type MoveEntry = { kind: 'hold'; net: NetChecker; move: NetMove };
export type Entry = SignEntry | NetEntry | MoveEntry;
export type Others = Readonly<Record<SignId, Entry>>;

type Hand = HandFrame['hands'][number];
type Signs = Numbers['signCheck'];

function size(h: Hand): number {
	const xs = h.points.map((p) => p[0]);
	const ys = h.points.map((p) => p[1]);
	return Math.max(Math.max(...xs) - Math.min(...xs), Math.max(...ys) - Math.min(...ys));
}

function mainHand(f: HandFrame): Hand | undefined {
	let best: Hand | undefined;
	for (const h of f.hands) if (!best || size(h) > size(best)) best = h;
	return best;
}

function scale(h: Hand, aspect = 1): number {
	return Math.hypot(aspect * (h.points[9][0] - h.points[0][0]), h.points[9][1] - h.points[0][1]);
}

function frameFeatures(f: HandFrame): number[] | null {
	const h = mainHand(f);
	if (!h) return null;
	const a = f.aspect ?? 1;
	const s = scale(h, a);
	if (s === 0) return null;
	const [x0, y0, z0] = h.points[0];
	const mirror = h.side === 'left' ? -1 : 1;
	return h.points.flatMap((p) => [(mirror * a * (p[0] - x0)) / s, (p[1] - y0) / s, (a * (p[2] - z0)) / s]);
}

export function normalize(frames: readonly HandFrame[]): number[] {
	return frames.flatMap((f) => frameFeatures(f) ?? []);
}

type Point = readonly number[];
const sub = (a: Point, b: Point): number[] => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const cross = (a: Point, b: Point): number[] => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const dot = (a: Point, b: Point) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const length = (a: Point) => Math.sqrt(dot(a, a));

const TIPS = [4, 8, 12, 16, 20];
// What the thumb tip is measured to: the other tips, the middle joints, the knuckles.
const TOUCH = [8, 12, 16, 20, 6, 10, 14, 18, 5, 9, 13, 17];

export function netFeatures(f: HandFrame): number[] | null {
	const v = frameFeatures(f);
	if (!v) return null;
	const p = Array.from({ length: 21 }, (_, i) => v.slice(3 * i, 3 * i + 3));
	const s = length(p[9]); // at least 1: its x and y alone have length 1
	const angles = TIPS.flatMap((tip) =>
		[tip - 3, tip - 2, tip - 1].map((b) => {
			const u = sub(p[b === tip - 3 ? 0 : b - 1], p[b]); // every finger's chain starts at the wrist
			const w = sub(p[b + 1], p[b]);
			return length(u) === 0 || length(w) === 0 ? Math.PI : Math.atan2(length(cross(u, w)), dot(u, w));
		})
	);
	const middle = p[9].map((c) => c / 2);
	const faces = cross(p[5], p[17]);
	const side = length(faces);
	return [
		...p.slice(1).flatMap((q) => [q[0], q[1]]),
		...angles,
		...TIPS.map((tip) => length(sub(p[tip], middle)) / s),
		...TOUCH.map((t) => length(sub(p[4], p[t])) / s),
		...[8, 12, 16].map((tip) => length(sub(p[tip], p[tip + 4])) / s),
		...p[9].map((c) => c / s),
		...faces.map((c) => (side > 0 ? c / side : 0))
	];
}

const layer = (v: readonly number[], to: Layer) => to.weights.map((row, j) => row.reduce((sum, w, i) => sum + w * v[i], 0) + to.bias[j]);

const sure = (z: number) => 1 / (1 + Math.exp(-Math.min(30, Math.max(-30, z))));
const scaled = (net: NetChecker, features: readonly number[]) => features.map((v, i) => (v - net.mean[i]) / net.spread[i]);

export function netScores(net: NetChecker, features: readonly number[]): number[] {
	const x = scaled(net, features);
	const units = layer(x, net.hidden).map((u) => Math.max(0, u));
	return layer(units, net.output).map(sure);
}

// The entries of a checker file, one a sign.
export function entriesOf(file: { version: 1 | 2; signs: Record<SignId, SignEntry> } | NetChecker): Others {
	if (file.version !== 3) return file.signs;
	return Object.fromEntries<Entry>([
		...file.letters.map((id, at): [SignId, Entry] => [id, { kind: 'hold', net: file, at }]),
		...(file.moves?.signs ?? []).map((move): [SignId, Entry] => [move.sign, { kind: 'hold', net: file, move }])
	]);
}

function weights(entry: SignEntry): number[] | null {
	if (!entry.spread) return null;
	const dw = entry.depthWeight ?? 1;
	return entry.spread.map((s, i) => (i % 3 === 2 ? dw : 1) / s);
}

function distance(a: readonly number[], b: readonly number[], w: readonly number[] | null = null): number {
	let sum = 0;
	for (let i = 0; i < a.length; i++) sum += ((a[i] - b[i]) * (w ? w[i] : 1)) ** 2;
	return Math.sqrt(sum);
}

function nearest(features: readonly number[], examples: readonly number[][], w: readonly number[] | null = null): number {
	let best = Infinity; // Math.min(...) of thousands of examples would overflow the call stack
	for (const e of examples) best = Math.min(best, distance(features, e, w));
	return best;
}

function median(values: readonly number[]): number {
	const v = [...values].sort((a, b) => a - b);
	const mid = Math.floor(v.length / 2);
	return v.length % 2 ? v[mid] : (v[mid - 1] + v[mid]) / 2;
}

export function pathFromFrames(frames: readonly HandFrame[]): number[][] {
	const kept = frames.flatMap((f) => {
		const h = mainHand(f);
		const a = f.aspect ?? 1;
		return h && scale(h, a) > 0 ? [{ h, a }] : [];
	});
	if (kept.length < 2) return [];
	const m = median(kept.map(({ h, a }) => scale(h, a)));
	const x0 = kept[0].a * kept[0].h.points[0][0];
	const y0 = kept[0].h.points[0][1];
	const pts = kept.map(({ h, a }) => [((h.side === 'left' ? -1 : 1) * (a * h.points[0][0] - x0)) / m, (h.points[0][1] - y0) / m]);
	const along = [0];
	for (let i = 1; i < pts.length; i++) along.push(along[i - 1] + Math.hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1]));
	const total = along[along.length - 1];
	if (total === 0) return Array.from({ length: PATH_POINTS }, () => [0, 0]);
	const out: number[][] = [];
	let j = 0;
	for (let k = 0; k < PATH_POINTS; k++) {
		const target = (total * k) / (PATH_POINTS - 1);
		while (j < pts.length - 2 && along[j + 1] < target) j++;
		const seg = along[j + 1] - along[j];
		const u = seg > 0 ? (target - along[j]) / seg : 0;
		out.push([pts[j][0] + u * (pts[j + 1][0] - pts[j][0]), pts[j][1] + u * (pts[j + 1][1] - pts[j][1])]);
	}
	return out;
}

export function pathLength(path: readonly number[][]): number {
	let sum = 0;
	for (let i = 1; i < path.length; i++) sum += Math.hypot(path[i][0] - path[i - 1][0], path[i][1] - path[i - 1][1]);
	return sum;
}

export function pathDistance(a: readonly number[][], b: readonly number[][]): number {
	let sum = 0;
	for (let i = 0; i < a.length; i++) sum += Math.hypot(a[i][0] - b[i][0], a[i][1] - b[i][1]);
	return sum / a.length;
}

const mean = (v: readonly number[]) => v.reduce((a, b) => a + b, 0) / v.length;

const inside = (h: Hand, n: Signs) =>
	h.points.every((p) => p[0] >= n.edgeMargin && p[0] <= 1 - n.edgeMargin && p[1] >= n.edgeMargin && p[1] <= 1 - n.edgeMargin);
const near = (f: HandFrame, h: Hand, n: Signs) => size(h) >= n.tooFarBelow && scale(h, f.aspect ?? 1) > 0;

function isUsable(f: HandFrame, n: Signs): boolean {
	const h = mainHand(f);
	return !!h && f.light >= n.tooDarkBelow && inside(h, n) && near(f, h, n);
}

export function cantSeeReason(frames: readonly HandFrame[], n: Signs): CantSeeReason {
	const withHand = frames.flatMap((f) => {
		const h = mainHand(f);
		return h ? [{ f, h }] : [];
	});
	// The light first: in a dark room the tracker often finds no hand at all (dark-room-message-1). No frame at all is NaN: no-hand.
	if (mean(frames.map((f) => f.light)) < n.tooDarkBelow) return 'too-dark';
	if (withHand.length === 0) return 'no-hand';
	const out = withHand.filter(({ h }) => !inside(h, n)).length;
	const far = withHand.filter(({ f, h }) => !near(f, h, n)).length;
	return out >= far ? 'partly-out' : 'too-far';
}

function lookAlikes(entry: SignEntry, others: Others): SignEntry[] {
	return entry.lookAlikes.map((id) => {
		const o = others[id];
		if (!o || 'net' in o) throw new Error(`no entry for look-alike ${id}`);
		return o;
	});
}

// made: how many strokes of a moving sign are made at this frame, 0 to 3. leads: a letter of version 3 leads the last leadMs.
export type FrameMark = { readonly t: number; readonly light: number; readonly usable: boolean; readonly good: boolean; readonly made?: number; readonly leads?: boolean };
// last, good and all: the last good frame, the good frames and all frames of a forgiving run (version 3), once it started.
export type HoldRun = { readonly start: number | null; readonly anyGood: boolean; readonly passedAt: number | null; readonly last?: number; readonly good?: number; readonly all?: number };
export const HOLD_START: HoldRun = { start: null, anyGood: false, passedAt: null };

type Spot = readonly [number, number];
type Kept = { t: number; tip: Spot; palm: number; scale: number; left: boolean; hand: number };
type Run = { score: number; along: number[]; length: number; before: number; starts: number[] };

const less = (a: Spot, b: Spot): Spot => [a[0] - b[0], a[1] - b[1]];
const sum = (v: readonly number[]) => v.reduce((a, b) => a + b, 0);
const turn = (a: readonly number[], b: readonly number[]) => a[0] * b[1] - a[1] * b[0];

function strokesMade(kept: readonly Kept[], rule: MoveRule, move: NetMove): number {
	const m = median(kept.map((k) => k.scale));
	const flip = 2 * kept.filter((k) => k.left).length > kept.length ? -1 : 1; // one side for the whole move: a side that flips would make the path jump
	const tip = kept.map(({ tip: [x, y] }): Spot => [(flip * x) / m, y / m]);
	let best: (Run | null)[] = [null, null, null];
	let last = 0;
	let way = 0; // made since the last rest
	for (let b = 1; b < tip.length; b++) {
		const step = less(tip[b], tip[last]);
		const length = Math.hypot(...step);
		if (!(length >= rule.step)) continue;
		if (kept[b].t - kept[last].t > rule.restMs) [best, way] = [[null, null, null], 0]; // after a rest the move starts again
		best = move.strokes.map((stroke, j) => {
			const before = j ? best[j - 1] : { score: 0, along: [0, 0, 0], length: 0, before: way, starts: [] };
			const here = best[j];
			const from = here && !(before && before.score > here.score) ? here : before && { ...before, starts: [...before.starts, last] };
			if (!from) return null;
			const along = step[0] * stroke[0] + step[1] * stroke[1];
			return {
				score: from.score + along - rule.cost * length,
				along: from.along.map((v, i) => (i === j ? v + along : v)),
				length: from.length + length,
				before: from.before,
				starts: from.starts
			};
		});
		last = b;
		way += length;
	}
	const made = (j: number): boolean => {
		const run = best[j];
		if (!run) return false;
		const total = sum(run.along);
		const start = run.starts[0];
		const strokes = run.starts.map((from, i) => less(tip[run.starts[i + 1] ?? last], tip[from])); // as made, start to end
		if (!(total >= (rule.minMove * (j + 1)) / 3 && total <= rule.maxMove && total >= move.passLine * run.length)) return false;
		if (!(run.before <= rule.maxBefore * Math.max(total, rule.minMove))) return false;
		if (!strokes.every((s, i) => run.along[i] >= move.minShare[i] * total && run.along[i] >= move.minCos * Math.hypot(...s))) return false;
		if (!(mean(kept.slice(start).map((k) => k.hand)) >= rule.handLine)) return false; // a hand score that is no number never passes
		if (j < 2) return true;
		const bends = [0, 1].every((i) => {
			const bend = turn(strokes[i], strokes[i + 1]) / (Math.hypot(...strokes[i]) * Math.hypot(...strokes[i + 1]));
			return (turn(move.strokes[i], move.strokes[i + 1]) > 0 ? bend : -bend) >= move.minBend[i]; // to the side the sign bends to
		});
		return bends && (flip * (kept[last].palm - kept[start].palm)) / (m * m) >= move.minPalm;
	};
	return ([2, 1, 0].find(made) ?? -1) + 1;
}

// How many strokes of the sign's move are made at this usable frame. Called once per try, with every usable frame in turn.
function moveTest(net: NetChecker, move: NetMove): (f: HandFrame, features: readonly number[]) => number {
	const rule = net.moves;
	let kept: Kept[] = [];
	return (f, features) => {
		const h = mainHand(f);
		if (!rule || !h) return 0;
		const a = f.aspect ?? 1;
		const spot = (i: number): Spot => [a * h.points[i][0], h.points[i][1]];
		const x = scaled(net, features).slice(40, 75);
		const hand = sure(x.reduce((z, v, i) => z + v * move.hand.weights[i], 0) + move.hand.bias);
		if (kept.length && f.t - kept[kept.length - 1].t > rule.gapMs) kept = [];
		kept = [...kept.filter((k) => f.t - k.t <= rule.maxMs), { t: f.t, tip: spot(move.point), palm: turn(less(spot(5), spot(0)), less(spot(17), spot(0))), scale: scale(h, a), left: h.side === 'left', hand }];
		return strokesMade(kept, rule, move);
	};
}

// Called once per try. The look-alikes and weights are built on the try's first usable frame, so a missing look-alike
// throws only then, as judge does (a try with no usable frame still answers can't-see).
export function frameTest(entry: Entry, n: Signs, others: Others = {}): (f: HandFrame) => FrameMark {
	let built: { alike: readonly SignEntry[]; w: readonly number[] | null } | undefined;
	const moved = 'move' in entry ? moveTest(entry.net, entry.move) : null;
	let kept: { t: number; scores: number[] }[] = [];
	return (f) => {
		const usable = isUsable(f, n);
		if (!usable) return { t: f.t, light: f.light, usable, good: false };
		if ('net' in entry) {
			const feats = netFeatures(f);
			// A depth that is no number: this frame cannot be read.
			if (!feats?.every(Number.isFinite)) return { t: f.t, light: f.light, usable: false, good: false };
			if ('move' in entry) {
				const made = moved?.(f, feats) ?? 0;
				return { t: f.t, light: f.light, usable, good: made === 3, made };
			}
			const scores = netScores(entry.net, feats);
			const own = scores[entry.at];
			kept = [...kept.filter((k) => f.t - k.t <= entry.net.hold.leadMs), { t: f.t, scores }];
			const sums = scores.map((_, i) => sum(kept.map((k) => k.scores[i])));
			const leads = sums.every((s) => sums[entry.at] >= s);
			return { t: f.t, light: f.light, usable, good: own >= entry.net.passLine && scores.every((s) => own >= s), leads };
		}
		built ??= { alike: lookAlikes(entry, others), w: weights(entry) }; // the asked entry's weights, for its look-alikes' examples too
		const { alike, w } = built;
		const feats = frameFeatures(f);
		const own = feats ? nearest(feats, entry.examples, w) : Infinity;
		const good = !!feats && own <= entry.passLine && alike.every((o) => nearest(feats, o.examples, w) - own >= entry.gap);
		return { t: f.t, light: f.light, usable, good };
	};
}

// One mark further along the run: a frame that is not good resets it; a pass, once reached, is kept.
export function holdStep(run: HoldRun, m: FrameMark, holdMs: number): HoldRun {
	if (run.passedAt !== null) return run;
	if (!m.good) return { ...run, start: null };
	const start = run.start ?? m.t;
	return { start, anyGood: true, passedAt: m.t - start >= holdMs ? m.t : null };
}

function forgivingStep(run: HoldRun, m: FrameMark, hold: ForgivingHold): HoldRun {
	if (run.passedAt !== null) return run;
	const { last = 0, good = 0, all = 0 } = run;
	const start = run.start !== null && m.t - last > hold.forgiveMs ? null : run.start;
	if (!m.good) return { ...run, start, all: all + 1 };
	if (start === null) return { start: m.t, anyGood: true, passedAt: null, last: m.t, good: 1, all: 1 };
	const next = { start, anyGood: true, last: m.t, good: good + 1, all: all + 1 };
	const passed = m.t - start >= hold.holdMs && next.good >= hold.minGood && next.good >= hold.goodShare * next.all && m.leads !== false;
	return { ...next, passedAt: passed ? m.t : null };
}

// The hold rule of an entry, and one mark further by it: the try, the answer and the live ring all step a run here.
// A move passes at its first good frame.
export const holdOf = (entry: Entry): HoldRule => ('move' in entry ? { holdMs: 0 } : 'net' in entry ? entry.net.hold : { holdMs: entry.holdMs });
export const stepHold = (run: HoldRun, m: FrameMark, rule: HoldRule): HoldRun =>
	'forgiveMs' in rule ? forgivingStep(run, m, rule) : holdStep(run, m, rule.holdMs);

export function answerFromMarks(entry: Entry, frames: readonly HandFrame[], marks: readonly FrameMark[], n: Signs): TryAnswer {
	const usable = marks.filter((m) => m.usable);
	if (usable.length === 0) return { kind: 'cant-see', reason: cantSeeReason(frames, n) };
	const hold = holdOf(entry);
	let run = HOLD_START;
	for (const m of marks) {
		run = stepHold(run, m, hold);
		if (run.passedAt !== null) return { kind: 'matched' };
	}
	const dim = mean(usable.map((m) => m.light)) < HINT_MARGIN * n.tooDarkBelow;
	if ('move' in entry) return { kind: 'not-matched', hint: dim ? 'light' : marks.some((m) => m.made) ? 'slower' : 'move' };
	return { kind: 'not-matched', hint: run.anyGood ? 'slower' : dim ? 'light' : 'distance' };
}

export function judge(entry: Entry, frames: readonly HandFrame[], n: Signs, others: Others = {}): TryAnswer {
	if (entry.kind === 'hold') return answerFromMarks(entry, frames, frames.map(frameTest(entry, n, others)), n);
	const usable = frames.filter((f) => isUsable(f, n));
	if (usable.length < 2) return { kind: 'cant-see', reason: cantSeeReason(frames, n) };
	const alike = lookAlikes(entry, others);
	const dim = mean(usable.map((f) => f.light)) < HINT_MARGIN * n.tooDarkBelow;
	return judgeMove(entry, usable, alike, dim, weights(entry)); // the asked entry's weights, for its look-alikes' examples too
}

function judgeMove(
	entry: SignEntry,
	usable: readonly HandFrame[],
	alike: readonly SignEntry[],
	dim: boolean,
	w: readonly number[] | null
): TryAnswer {
	const minMove = entry.minMove ?? 0;
	let bestOwnShape = Infinity;
	let bestFrame: number[] = [];
	for (const f of usable) {
		const feats = frameFeatures(f);
		if (!feats) continue;
		const own = nearest(feats, entry.examples, w);
		if (own < bestOwnShape) [bestOwnShape, bestFrame] = [own, feats];
	}
	const path = pathFromFrames(usable);
	const len = pathLength(path);
	const pathTo = (refs: readonly number[][][]) => Math.min(...refs.map((r) => pathDistance(path, r)));
	const ownPath = path.length ? pathTo(entry.pathExamples ?? []) : Infinity;
	const clear = alike.every((o) =>
		o.kind === 'move' && o.pathExamples?.length
			? pathTo(o.pathExamples) - ownPath >= entry.gap
			: nearest(bestFrame, o.examples, w) - bestOwnShape >= entry.gap
	);
	if (bestOwnShape <= entry.passLine && len >= minMove && ownPath <= entry.passLine && clear) return { kind: 'matched' };
	return { kind: 'not-matched', hint: dim ? 'light' : len < minMove ? 'slower' : 'distance' };
}
