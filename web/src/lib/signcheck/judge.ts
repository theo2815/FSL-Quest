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
 * (one frame shows no path, RG-5), the answer is cant-see: no-hand when no frame has a hand; else too-dark when the mean
 * light of all frames is under tooDarkBelow; else partly-out when at least as many hand frames have a point outside the
 * margin as have a main hand that is not near; else too-far.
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
export type Others = Readonly<Record<SignId, SignEntry>>;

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
	if (withHand.length === 0) return 'no-hand';
	if (mean(frames.map((f) => f.light)) < n.tooDarkBelow) return 'too-dark';
	const out = withHand.filter(({ h }) => !inside(h, n)).length;
	const far = withHand.filter(({ f, h }) => !near(f, h, n)).length;
	return out >= far ? 'partly-out' : 'too-far';
}

function lookAlikes(entry: SignEntry, others: Others): SignEntry[] {
	return entry.lookAlikes.map((id) => {
		const o = others[id];
		if (!o) throw new Error(`no entry for look-alike ${id}`);
		return o;
	});
}

export type FrameMark = { readonly t: number; readonly light: number; readonly usable: boolean; readonly good: boolean };
export type HoldRun = { readonly start: number | null; readonly anyGood: boolean; readonly passedAt: number | null };
export const HOLD_START: HoldRun = { start: null, anyGood: false, passedAt: null };

// Called once per try. The look-alikes and weights are built on the try's first usable frame, so a missing look-alike
// throws only then, as judge does (a try with no usable frame still answers can't-see).
export function frameTest(entry: SignEntry, n: Signs, others: Others = {}): (f: HandFrame) => FrameMark {
	let built: { alike: readonly SignEntry[]; w: readonly number[] | null } | undefined;
	return (f) => {
		const usable = isUsable(f, n);
		if (!usable) return { t: f.t, light: f.light, usable, good: false };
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

export function answerFromMarks(entry: SignEntry, frames: readonly HandFrame[], marks: readonly FrameMark[], n: Signs): TryAnswer {
	const usable = marks.filter((m) => m.usable);
	if (usable.length === 0) return { kind: 'cant-see', reason: cantSeeReason(frames, n) };
	let run = HOLD_START;
	for (const m of marks) {
		run = holdStep(run, m, entry.holdMs);
		if (run.passedAt !== null) return { kind: 'matched' };
	}
	const dim = mean(usable.map((m) => m.light)) < HINT_MARGIN * n.tooDarkBelow;
	return { kind: 'not-matched', hint: run.anyGood ? 'slower' : dim ? 'light' : 'distance' };
}

export function judge(entry: SignEntry, frames: readonly HandFrame[], n: Signs, others: Others = {}): TryAnswer {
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
