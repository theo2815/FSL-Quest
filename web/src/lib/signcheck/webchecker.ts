// The real checker of the website (S3-18b): the camera, the eyes and the judge behind the one SignChecker plug (AR-4).
// A frame lives only in the local array of one tryOnce and is dropped when it returns, and in an open live feed
// (live.ts) until it closes: nothing is stored, logged or sent (FR-42). The ten-second load limit is the camera-run helper's (S3-12a), not this file's.
import type { Numbers } from '#lib/core/numbers.ts';
import numbersJson from '#shared/rules/numbers.json';

const numbers: Numbers = numbersJson;
import { createCamera } from './camera.ts';
import { createEyes } from './eyes.ts';
import { answerFromMarks, frameTest, HOLD_START, holdStep, judge, type FrameMark, type HandFrame } from './judge.ts';
import { createLive, type LiveTry } from './live.ts';
import { loadModels, type CheckerFile } from './load.ts';
import { CheckerError, type CheckerFailure, type CheckerState, type SignChecker } from './signchecker.ts';

export type WebCheckerParts = {
	createCamera?: typeof createCamera;
	createEyes?: typeof createEyes;
	loadModels?: typeof loadModels;
	wait?: (ms: number) => Promise<void>;
	numbers?: Numbers['signCheck'];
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
function wellFormed(file: CheckerFile | null | undefined): boolean {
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

export function createWebChecker(parts: WebCheckerParts = {}): SignChecker {
	const camera = (parts.createCamera ?? createCamera)();
	const load = parts.loadModels ?? loadModels;
	const makeEyes = parts.createEyes ?? createEyes;
	const wait = parts.wait ?? ((ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms)));
	const n = parts.numbers ?? numbers.signCheck;
	const listeners = new Set<(s: CheckerState) => void>();
	let state: CheckerState = 'loading';
	let file: CheckerFile | null = null;
	let eyes: ReturnType<typeof createEyes> | null = null;
	let dropFrames: (() => void) | null = null;
	// One collector per try in flight, so tries at the same time each get every frame.
	const collecting = new Set<(f: HandFrame) => void>();
	// The open live feeds, and the tries in flight: the feeds follow the newest (F-455). stop() closes every feed (F-494).
	const lives = new Set<ReturnType<typeof createLive>>();
	const trying: LiveTry[] = [];
	// Counts stop() calls, so a start or a try still waiting knows it was stopped meanwhile.
	let stops = 0;

	const setState = (next: CheckerState) => {
		if (state === next) return;
		state = next;
		for (const cb of [...listeners]) cb(next);
	};

	function stop() {
		stops++;
		dropFrames?.();
		dropFrames = null;
		eyes?.stop();
		eyes = null;
		camera.stop();
		file = null;
		collecting.clear();
		trying.length = 0;
		for (const l of [...lives]) l.feed.close();
		setState('loading');
	}

	async function start(): Promise<void> {
		// A second start never leaves the first camera or worker running.
		if (eyes || camera.stream) stop();
		setState('loading');
		const asked = stops;
		const stopped = () => {
			if (stops === asked) return;
			throw new CheckerError('stopped');
		};
		try {
			const stream = await camera.open();
			stopped();
			let bundle;
			try {
				bundle = await load();
			} catch {
				throw new CheckerError('load');
			}
			stopped();
			if (!wellFormed(bundle.checker)) throw new CheckerError('load');
			const e = (eyes = makeEyes(bundle));
			dropFrames = e.onFrame((f) => {
				for (const take of collecting) take(f);
				setState(f.hands.length > 0 ? 'hands-seen' : 'ready');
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
			file = bundle.checker;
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
		cameraOn: camera.isOn,
		onCamera: camera.onChange,
		start,
		async tryOnce(sign, windowMs) {
			const entry = file && Object.hasOwn(file.signs, sign) ? file.signs[sign] : undefined;
			if (!file || !entry) throw new CheckerError('load');
			const signs = file.signs;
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
			const now: LiveTry = { holdMs: entry.holdMs, mark: null };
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
			// A hold sign passes as soon as its run reaches holdMs: more frames never break a run that passed (judge.ts),
			// so the early answer is the whole-window answer, only sooner. Each poll steps the run over the new marks only.
			let run = HOLD_START;
			let stepped = 0;
			const heldAlready = () => {
				for (; stepped < marks.length && run.passedAt === null; stepped++) run = holdStep(run, marks[stepped], entry.holdMs);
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
			// The camera ends itself on pagehide, a track that ends or a permission taken back: the try says so.
			if (!camera.stream) {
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
