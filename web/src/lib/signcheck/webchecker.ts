// The real checker of the website (S3-18b): the camera, the eyes and the judge behind the one SignChecker plug (AR-4).
// A frame lives only in the local array of one tryOnce and is dropped when it returns, and in an open live feed
// (live.ts) until it closes: nothing is stored, logged or sent (FR-42). The load limit is loadLimit's (signchecker.ts), not this file's.
import type { Numbers } from '#lib/core/numbers.ts';
import numbersJson from '#shared/rules/numbers.json';

const numbers: Numbers = numbersJson;
import { createCamera } from './camera.ts';
import { createEyes } from './eyes.ts';
import { answerFromMarks, entriesOf, frameTest, HOLD_START, holdOf, judge, stepHold, type FrameMark, type HandFrame, type NetChecker, type Others } from './judge.ts';
import { createLive, type LiveTry } from './live.ts';
import { loadModels, modelsSaved, type CheckerFile, type ModelBundle } from './load.ts';
import { CheckerError, type CheckerFailure, type CheckerState, type SignChecker } from './signchecker.ts';
import { createSteady } from './steady.ts';
import { beginTrail, note } from './trail.ts';

export type WebCheckerParts = {
	createCamera?: typeof createCamera;
	createEyes?: typeof createEyes;
	loadModels?: typeof loadModels;
	modelsSaved?: typeof modelsSaved;
	wait?: (ms: number) => Promise<void>;
	numbers?: Numbers['signCheck'];
	/** Told once when a camera step ends: ms from asking for the camera to the first checked frame, and checked frames a second. */
	stats?: (readyMs: number, fps: number) => void;
};

// How often a hold sign's run is stepped over the frames marked so far: short enough to feel instant, long enough to cost little.
const POLL_MS = 250;

const EYES_FAILURES: ReadonlySet<string> = new Set<CheckerFailure>(['too-old', 'stopped']);

const num = (v: unknown): v is number => typeof v === 'number' && Number.isFinite(v);
const listOf = (v: unknown, size: number, item: (x: unknown) => boolean) => Array.isArray(v) && v.length === size && v.every(item);

// load.ts only casts the parsed file: its version, every look-alike as an own entry (never a prototype member), and
// every number finite in lists of the sizes the judge reads (63 a frame, 16 [dx, dy] a path), and a hold of more than
// 0 ms, so a bad file fails closed (RG-5): JSON reads 1e999 as Infinity, and a pass line of Infinity would pass any hand.
// A version 2 entry carries the weights of its distances, 63 spreads of at least 1e-6 and a depthWeight from 0 to 1, so
// every weight depthWeight / spread is finite; a version 1 entry carries neither (RG-5b).
function wellFormed(file: CheckerFile | null | undefined): file is CheckerFile {
	if ((file?.version !== 1 && file?.version !== 2) || typeof file.signs !== 'object' || file.signs === null) return false;
	const signs = file.signs;
	const v2 = file.version === 2;
	return Object.values(signs).every(
		(e) =>
			typeof e === 'object' &&
			e !== null &&
			(e.kind === 'hold' || e.kind === 'move') &&
			num(e.passLine) &&
			e.passLine > 0 &&
			num(e.gap) &&
			e.gap > 0 &&
			num(e.holdMs) &&
			(e.kind === 'move' ? e.holdMs >= 0 : e.holdMs > 0) &&
			Array.isArray(e.examples) &&
			e.examples.length > 0 &&
			e.examples.every((r) => listOf(r, 63, num)) &&
			(e.kind === 'hold'
				? e.minMove === undefined && e.pathExamples === undefined
				: num(e.minMove) &&
					e.minMove > 0 &&
					Array.isArray(e.pathExamples) &&
					e.pathExamples.length > 0 &&
					e.pathExamples.every((p) => listOf(p, 16, (q) => listOf(q, 2, num)))) &&
			Array.isArray(e.lookAlikes) &&
			e.lookAlikes.every((id) => Object.hasOwn(signs, id)) &&
			(v2
				? listOf(e.spread, 63, (x) => num(x) && x >= 1e-6) && num(e.depthWeight) && e.depthWeight >= 0 && e.depthWeight <= 1
				: e.spread === undefined && e.depthWeight === undefined)
	);
}

const only = (v: unknown, keys: readonly string[]) =>
	typeof v === 'object' && v !== null && Object.keys(v).length === keys.length && keys.every((k) => Object.hasOwn(v, k));
const above0 = (v: unknown) => num(v) && v > 0;
// rows rows of width numbers, and one bias a row.
const layerOf = (v: NetChecker['hidden'], rows: number, width: number) =>
	only(v, ['weights', 'bias']) && listOf(v.weights, rows, (r) => listOf(r, width, num)) && listOf(v.bias, rows, num);

const signId = (id: unknown): id is string => typeof id === 'string' && /^sign-[a-z0-9-]+$/.test(id);

// The signs that move (SC-ALPHABET-1): the same care, and no sign that is also a letter.
function wellFormedMoves(m: NetChecker['moves'], letters: readonly string[]): boolean {
	return (
		only(m, ['maxMs', 'gapMs', 'restMs', 'step', 'cost', 'minMove', 'maxMove', 'maxBefore', 'handLine', 'signs']) &&
		!!m &&
		[m.maxMs, m.gapMs, m.restMs, m.step, m.cost, m.minMove, m.maxMove, m.maxBefore, m.handLine].every(above0) &&
		m.maxMs <= 10000 && // all of it is read again at every frame
		[m.cost, m.handLine].every((v) => v <= 1) &&
		Array.isArray(m.signs) &&
		m.signs.length > 0 &&
		m.signs.every(
			(s) =>
				only(s, ['sign', 'point', 'strokes', 'passLine', 'minShare', 'minCos', 'minBend', 'minPalm', 'hand']) &&
				signId(s.sign) &&
				Number.isInteger(s.point) &&
				s.point >= 0 &&
				s.point <= 20 &&
				listOf(s.strokes, 3, (p) => listOf(p, 2, num) && Math.abs(Math.hypot(...(p as number[])) - 1) < 1e-3) &&
				above0(s.passLine) &&
				listOf(s.minShare, 3, above0) &&
				listOf(s.minBend, 2, num) &&
				[s.passLine, s.minCos, ...s.minShare, ...s.minBend].every((v) => num(v) && v >= 0 && v <= 1) &&
				num(s.minPalm) &&
				only(s.hand, ['weights', 'bias']) &&
				listOf(s.hand.weights, 35, num) &&
				num(s.hand.bias)
		) &&
		new Set([...letters, ...m.signs.map((s) => s.sign)]).size === letters.length + m.signs.length
	);
}

// The same for a version 3 file (SC-SMARTER-2b), as tools/content.py checker_faults: its own fields and no other, sizes
// that agree, every number finite and in its range, and each letter a sign id, once.
function wellFormedNet(f: NetChecker): boolean {
	return (
		only(f, ['version', 'letters', 'mean', 'spread', 'hidden', 'output', 'passLine', 'hold', ...(Object.hasOwn(f, 'moves') ? ['moves'] : [])]) &&
		Array.isArray(f.letters) &&
		f.letters.length >= 2 &&
		f.letters.every(signId) &&
		new Set(f.letters).size === f.letters.length &&
		listOf(f.mean, 81, num) &&
		listOf(f.spread, 81, (x) => num(x) && x >= 1e-6) &&
		Array.isArray(f.hidden?.weights) &&
		f.hidden.weights.length > 0 &&
		layerOf(f.hidden, f.hidden.weights.length, 81) &&
		layerOf(f.output, f.letters.length, f.hidden.weights.length) &&
		num(f.passLine) &&
		f.passLine >= 0.5 &&
		f.passLine <= 1 &&
		only(f.hold, ['holdMs', 'forgiveMs', 'minGood', 'goodShare', 'leadMs']) &&
		above0(f.hold.holdMs) &&
		above0(f.hold.forgiveMs) &&
		Number.isInteger(f.hold.minGood) &&
		f.hold.minGood >= 1 &&
		above0(f.hold.goodShare) &&
		f.hold.goodShare <= 1 &&
		above0(f.hold.leadMs) &&
		f.hold.leadMs <= 10000 && // all of it is read again at every frame
		(!Object.hasOwn(f, 'moves') || wellFormedMoves(f.moves, f.letters))
	);
}

const readable = (file: ModelBundle['checker'] | null | undefined) => (file?.version === 3 ? wellFormedNet(file) : wellFormed(file));

export function createWebChecker(parts: WebCheckerParts = {}): SignChecker {
	const camera = (parts.createCamera ?? createCamera)();
	const load = parts.loadModels ?? loadModels;
	const areSaved = parts.modelsSaved ?? modelsSaved;
	const makeEyes = parts.createEyes ?? createEyes;
	const wait = parts.wait ?? ((ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms)));
	const n = parts.numbers ?? numbers.signCheck;
	const listeners = new Set<(s: CheckerState) => void>();
	const cameraListeners = new Set<() => void>();
	const tellCamera = () => {
		for (const cb of [...cameraListeners]) cb();
	};
	camera.onChange(tellCamera);
	let state: CheckerState = 'loading';
	let entries: Others | null = null;
	let eyes: ReturnType<typeof createEyes> | null = null;
	let dropFrames: (() => void) | null = null;
	// One collector per try in flight, so tries at the same time each get every frame.
	const collecting = new Set<(f: HandFrame) => void>();
	// The open live feeds, and the tries in flight: the feeds follow the newest (F-455). stop() closes every feed (F-494).
	const lives = new Set<ReturnType<typeof createLive>>();
	const trying: LiveTry[] = [];
	// Counts stop() calls, so a start or a try still waiting knows it was stopped meanwhile.
	let stops = 0;
	let downloading = false;
	// The open camera step, in numbers only: when the camera was asked for, its first checked frame, how many came.
	let step: { asked: number; first: number; count: number } | null = null;

	const setState = (next: CheckerState) => {
		if (state === next) return;
		state = next;
		for (const cb of [...listeners]) cb(next);
	};
	// One frame that loses the hand never flips the Ready words (camera-steady-web). It is told only hand or no hand, no points.
	const hands = createSteady((d) => setState(d ? 'hands-seen' : 'ready'));

	function stop() {
		stops++;
		downloading = false;
		const ended = step;
		const end = performance.now();
		step = null;
		dropFrames?.();
		dropFrames = null;
		hands.stop();
		eyes?.stop();
		eyes = null;
		camera.stop();
		entries = null;
		collecting.clear();
		trying.length = 0;
		for (const l of [...lives]) l.feed.close();
		setState('loading');
		if (!ended) return;
		const { asked, first, count } = ended;
		// No frame is -1, never a made-up time; the first frame starts the count, so one frame alone has no rate.
		parts.stats?.(count > 0 ? Math.round(first - asked) : -1, count > 1 && end > first ? ((count - 1) * 1000) / (end - first) : 0);
	}

	async function start(): Promise<void> {
		// A second start never leaves the first camera or worker running.
		if (eyes || camera.stream) stop();
		setState('loading');
		beginTrail();
		const asked = stops;
		const speed = (step = { asked: performance.now(), first: 0, count: 0 });
		const stopped = () => {
			if (stops === asked) return;
			throw new CheckerError('stopped');
		};
		try {
			const stream = await camera.open();
			stopped();
			// Beside the load, so it holds nothing up; only once the camera is open, so a camera that hangs is told soon.
			void areSaved().then((yes) => {
				downloading = !yes && stops === asked && state === 'loading';
				if (downloading) tellCamera();
			});
			let bundle;
			try {
				bundle = await load();
				note('files loaded');
			} catch (e) {
				note('files did not load', e);
				throw new CheckerError('load');
			}
			stopped();
			if (!readable(bundle.checker)) throw new CheckerError('load');
			const e = (eyes = makeEyes(bundle));
			dropFrames = e.onFrame((f) => {
				if (speed.count++ === 0) speed.first = performance.now();
				for (const take of collecting) take(f);
				hands.frame({ hand: f.hands.length > 0 ? [] : null, aspect: 1, matching: false, ring: 0 });
				// After the tries took the frame, so the feed reads this frame's own mark; a feed's fault never reaches the eyes.
				for (const l of lives)
					try {
						l.frame(f, trying.at(-1) ?? null);
					} catch {
						// The try's frame is already taken: only this frame's live view is lost.
					}
			});
			try {
				await e.start(stream);
			} catch (err) {
				const reason = err instanceof Error ? err.message : '';
				throw new CheckerError(EYES_FAILURES.has(reason) ? (reason as CheckerFailure) : 'load');
			}
			stopped();
			entries = entriesOf(bundle.checker);
			downloading = false;
			setState('ready');
		} catch (err) {
			// A stop() that came meanwhile already ended everything, and it is the reason, whatever failed after it.
			if (stops !== asked) throw new CheckerError('stopped');
			stop();
			throw err instanceof CheckerError ? err : new CheckerError('load');
		}
	}

	return {
		get state() {
			return state;
		},
		get stream() {
			return camera.stream;
		},
		onState(cb) {
			listeners.add(cb);
			return () => void listeners.delete(cb);
		},
		downloading: () => downloading,
		asking: camera.isAsking,
		cameraOn: camera.isOn,
		onCamera(cb) {
			cameraListeners.add(cb);
			return () => void cameraListeners.delete(cb);
		},
		start,
		async tryOnce(sign, windowMs) {
			const signs = entries;
			const entry = signs && Object.hasOwn(signs, sign) ? signs[sign] : undefined;
			if (!signs || !entry) throw new CheckerError('load');
			const hold = holdOf(entry);
			const asked = stops;
			// Not named frames: that name is walled inside signcheck (eslint.config.js).
			const taken: HandFrame[] = [];
			// A hold sign's frames are marked once each, as they come (F-461): the poll and the answer read the same marks.
			// A throw while marking (a look-alike with no entry, or any input the judge cannot read) is kept and ends the try
			// in load: it fails closed, never a pass.
			const test = entry.kind === 'hold' ? frameTest(entry, n, signs) : null;
			const marks: FrameMark[] = [];
			let broken = false;
			// The live feed reads each frame's mark here, never a second test (F-455).
			const now: LiveTry = { ...hold, mark: null, ...('move' in entry && { tip: entry.move.point }) };
			const take = (f: HandFrame) => {
				taken.push(f);
				now.mark = null;
				if (!test || broken) return;
				try {
					marks.push((now.mark = test(f)));
				} catch {
					broken = true;
				}
			};
			collecting.add(take);
			trying.push(now);
			// A hold sign passes as soon as its run holds long enough: more frames never break a run that passed (judge.ts),
			// so the early answer is the whole-window answer, only sooner. Each poll steps the run over the new marks only.
			let run = HOLD_START;
			let stepped = 0;
			const heldAlready = () => {
				for (; stepped < marks.length && run.passedAt === null; stepped++) run = stepHold(run, marks[stepped], hold);
				return run.passedAt !== null;
			};
			try {
				// One step loop for both kinds: it ends early when the camera ends; only a hold sign is judged early.
				for (let left = windowMs; left > 0 && stops === asked && camera.stream; left -= POLL_MS) {
					await wait(Math.min(POLL_MS, left));
					if (entry.kind === 'hold' && heldAlready()) break;
				}
			} finally {
				collecting.delete(take);
				if (trying.includes(now)) trying.splice(trying.indexOf(now), 1);
			}
			if (stops !== asked) throw new CheckerError('stopped');
			// The camera ends itself on pagehide, a track that ends or a permission taken back: the try says so. So does a try
			// that no picture reached (a frozen camera, a dead hand finder): one picture is enough to be only slow.
			if (!camera.stream || taken.length === 0) {
				note(`the try ended with ${taken.length} pictures checked`);
				stop();
				throw new CheckerError('stopped');
			}
			if (broken) throw new CheckerError('load');
			if (entry.kind === 'hold') return answerFromMarks(entry, taken, marks, n);
			try {
				return judge(entry, taken, n, signs);
			} catch {
				throw new CheckerError('load'); // a look-alike with no entry: a broken checker file
			}
		},
		stop,
		openLive() {
			const l = createLive(n, () => lives.delete(l));
			lives.add(l);
			return l.feed;
		}
	};
}
