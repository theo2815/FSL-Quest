// Made-up camera result for tests and the camera build only (S3-09c adds the wall and the plant).
// Holds the marker FSLQ-STANDIN so a built file that accidentally pulls it in can be caught.
//
// The scripted live feed (LH-3, F-460), for the browser tests of the live hand. A step may carry
// `live: [{ show, ms }, ...]`: while that try runs, the stand-in plays one made-up frame every STANDIN_FRAME_MS for each
// stretch in order, then gives the step's answer. show is one of:
//   "away"  - the made-up hand is seen and usable, not matching the asked sign;
//   "match" - the hand matches: the ring rises and is full after STANDIN_HOLD_MS of matching;
//   "gone"  - no hand in the picture (a can't-see stretch: the cue says no-hand).
// A gone stretch shows the no-hand cue only after about 0.5 s and a match stretch the hold cue only after about 0.3 s:
// live.ts's own steadiness. After the answer one frame with no try in flight goes out, so the ring and cue reset; with two
// tries at once only the newest one's frames go out. The stand-in only scripts each frame's mark; the run, the ring and the cues are live.ts's own (rule 2). A step with no
// live answers at once and its try sends nothing, so without a live script the stand-in draws nothing.
import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import numbersJson from '#shared/rules/numbers.json' with { type: 'json' };
import type { HandFrame, HandPoint } from './judge.ts';
import { createLive, type LiveTry } from './live.ts';
import {
	CheckerError,
	type CantSeeReason,
	type CheckerFailure,
	type CheckerState,
	type Hint,
	type SignChecker,
	type TryAnswer
} from './signchecker.ts';

export type LiveShow = 'away' | 'match' | 'gone';
export type LiveStretch = { show: LiveShow; ms: number };
export type StandInStep = TryAnswer & { live?: LiveStretch[] };
export const STANDIN_MARK = 'FSLQ-STANDIN';
export const STANDIN_KEY = 'fslq.standin';
export const STANDIN_FRAME_MS = 40;
export const STANDIN_HOLD_MS = 1000;
const MAX_STRETCH_MS = 60_000;
const SHOWS: ReadonlySet<string> = new Set<LiveShow>(['away', 'match', 'gone']);
const numbers: Numbers = numbersJson;

// A hand-built open hand (never a person's): the wrist, then four points up each of five fanned fingers, in the
// tracker's order, in the middle of the picture.
const HAND: readonly HandPoint[] = [
	[0.5, 0.75, 0],
	...[-2, -1, 0, 1, 2].flatMap((k) =>
		[1, 2, 3, 4].map((j): HandPoint => [0.5 + k * 0.03 * (1 + j * 0.4), 0.7 - j * (k === -2 ? 0.04 : 0.06), 0])
	)
];

const HINTS: ReadonlySet<string> = new Set<Hint>(['light', 'distance', 'slower']);
const REASONS: ReadonlySet<string> = new Set<CantSeeReason>(['no-hand', 'partly-out', 'too-dark', 'too-far']);
const FAILURES: ReadonlySet<string> = new Set<CheckerFailure>([
	'load',
	'too-old',
	'stopped',
	'refused',
	'blocked',
	'missing',
	'in-use'
]);

const copyStep = (step: TryAnswer): TryAnswer => {
	if (step.kind === 'matched') return { kind: 'matched' };
	if (step.kind === 'not-matched') return { kind: 'not-matched', hint: step.hint };
	return { kind: 'cant-see', reason: step.reason };
};

export function createStandInChecker(
	script: StandInStep[],
	opts?: { failStart?: CheckerFailure; loadMs?: number }
): SignChecker & {
	readonly starts: number;
	readonly stops: number;
	readonly asked: SignId[];
	handsSeen(on: boolean): void;
} {
	const steps = script.map((s) => ({ answer: copyStep(s), live: s.live?.map((l) => ({ ...l })) ?? [] }));
	const lives = new Set<ReturnType<typeof createLive>>();
	const playing = new Set<() => void>();
	let clock = 0;
	let newest: LiveTry | null = null;
	const listeners = new Set<(s: CheckerState) => void>();
	const asked: SignId[] = [];
	let state: CheckerState = 'loading';
	let starts = 0;
	let stops = 0;
	let nextStep = 0;
	let startEpoch = 0;
	let pendingTimer: ReturnType<typeof setTimeout> | null = null;
	let cancelPending: (() => void) | null = null;

	const setState = (next: CheckerState) => {
		if (state === next) return;
		state = next;
		for (const cb of [...listeners]) cb(next);
	};

	const clearPending = () => {
		if (pendingTimer !== null) {
			clearTimeout(pendingTimer);
			pendingTimer = null;
		}
		if (cancelPending !== null) {
			const cancel = cancelPending;
			cancelPending = null;
			cancel();
		}
	};

	return {
		get state() {
			return state;
		},
		stream: null,
		get starts() {
			return starts;
		},
		get stops() {
			return stops;
		},
		get asked() {
			return [...asked];
		},
		onState(cb) {
			listeners.add(cb);
			return () => {
				listeners.delete(cb);
			};
		},
		async start() {
			starts += 1;
			startEpoch += 1;
			const epoch = startEpoch;
			clearPending();
			const loadMs = opts?.loadMs ?? 0;
			if (loadMs > 0) {
				await new Promise<void>((resolve, reject) => {
					cancelPending = () => reject(new CheckerError('stopped'));
					pendingTimer = setTimeout(() => {
						if (epoch === startEpoch) {
							pendingTimer = null;
							cancelPending = null;
						}
						resolve();
					}, loadMs);
				});
			}
			if (epoch !== startEpoch) {
				throw new CheckerError('stopped');
			}
			if (opts?.failStart) {
				throw new CheckerError(opts.failStart);
			}
			setState('ready');
		},
		tryOnce(sign: SignId) {
			asked.push(sign);
			if (nextStep >= steps.length) {
				return Promise.reject(new Error(`${STANDIN_MARK}: the script is used up`));
			}
			const { answer, live } = steps[nextStep++];
			if (live.length === 0) return Promise.resolve(copyStep(answer));
			// Played whether or not a feed is open, so the answer's timing never depends on one (rule 4).
			const marks = live.flatMap(({ show, ms }) => Array<LiveShow>(Math.max(1, Math.round(ms / STANDIN_FRAME_MS))).fill(show));
			const now: LiveTry = { holdMs: STANDIN_HOLD_MS, mark: null };
			return new Promise<TryAnswer>((resolve, reject) => {
				let timer: ReturnType<typeof setTimeout>;
				let ended = false;
				newest = now;
				// Sends a frame to every open feed, only for the newest try, as the real checker does (webchecker.ts).
				const send = (show: LiveShow, mark: LiveTry | null) => {
					if (newest !== now) return;
					clock += STANDIN_FRAME_MS;
					const seen = show !== 'gone';
					const f: HandFrame = { t: clock, light: 0.8, hands: seen ? [{ side: 'right', points: HAND.map((p): HandPoint => [p[0], p[1], p[2]]) }] : [] };
					if (mark) mark.mark = { t: f.t, light: f.light, usable: seen, good: show === 'match' };
					for (const l of [...lives]) l.frame(f, mark);
				};
				let i = 0;
				const end = () => {
					ended = true;
					clearTimeout(timer);
					playing.delete(end);
					reject(new CheckerError('stopped'));
				};
				playing.add(end);
				const tick = () => {
					if (i === marks.length) {
						playing.delete(end);
						// One frame with no try in flight, so the feed lets go of the ring and the cue as the real one does.
						send(marks[i - 1], null);
						return resolve(copyStep(answer));
					}
					send(marks[i], now);
					i += 1;
					if (!ended) timer = setTimeout(tick, STANDIN_FRAME_MS);
				};
				tick();
			});
		},
		openLive() {
			const l = createLive(numbers.signCheck, () => lives.delete(l));
			lives.add(l);
			return l.feed;
		},
		stop() {
			stops += 1;
			startEpoch += 1;
			clearPending();
			for (const end of [...playing]) end();
			for (const l of [...lives]) l.feed.close();
			setState('loading');
		},
		handsSeen(on: boolean) {
			if (on && state === 'ready') {
				setState('hands-seen');
			} else if (!on && state === 'hands-seen') {
				setState('ready');
			}
		}
	};
}

const MAX_LOAD_MS = 2_147_483_647;
const PAYLOAD_KEYS = new Set(['script', 'failStart', 'loadMs']);

const isRecord = (value: unknown): value is Record<string, unknown> =>
	typeof value === 'object' && value !== null && !Array.isArray(value);

function assertOnlyKeys(obj: Record<string, unknown>, allowed: ReadonlySet<string>, label: string): void {
	for (const key of Object.keys(obj)) {
		if (!allowed.has(key)) throw new Error(`${STANDIN_MARK}: unexpected ${label} key ${JSON.stringify(key)}`);
	}
}

const MATCHED_KEYS = new Set(['kind']);
const NOT_MATCHED_KEYS = new Set(['kind', 'hint']);
const CANT_SEE_KEYS = new Set(['kind', 'reason']);
const STRETCH_KEYS = new Set(['show', 'ms']);

function parseStretch(raw: unknown): LiveStretch {
	if (!isRecord(raw)) throw new Error(`${STANDIN_MARK}: each live stretch must be an object`);
	assertOnlyKeys(raw, STRETCH_KEYS, 'live stretch');
	if (typeof raw.show !== 'string' || !SHOWS.has(raw.show)) throw new Error(`${STANDIN_MARK}: unknown show ${JSON.stringify(raw.show)}`);
	if (typeof raw.ms !== 'number' || !Number.isFinite(raw.ms) || raw.ms <= 0 || raw.ms > MAX_STRETCH_MS) {
		throw new Error(`${STANDIN_MARK}: invalid live ms ${JSON.stringify(raw.ms)}`);
	}
	return { show: raw.show as LiveShow, ms: raw.ms };
}

function parseStep(raw: unknown): StandInStep {
	if (!isRecord(raw)) throw new Error(`${STANDIN_MARK}: each step must be an object`);
	if ('live' in raw) {
		if (!Array.isArray(raw.live)) throw new Error(`${STANDIN_MARK}: live must be a list`);
		const { live, ...answer } = raw;
		return { ...parseAnswer(answer), live: live.map(parseStretch) };
	}
	return parseAnswer(raw);
}

function parseAnswer(raw: Record<string, unknown>): TryAnswer {
	if (raw.kind === 'matched') {
		assertOnlyKeys(raw, MATCHED_KEYS, 'step');
		return { kind: 'matched' };
	}
	if (raw.kind === 'not-matched') {
		assertOnlyKeys(raw, NOT_MATCHED_KEYS, 'step');
		if (typeof raw.hint !== 'string' || !HINTS.has(raw.hint)) {
			throw new Error(`${STANDIN_MARK}: unknown hint ${JSON.stringify(raw.hint)}`);
		}
		return { kind: 'not-matched', hint: raw.hint as Hint };
	}
	if (raw.kind === 'cant-see') {
		assertOnlyKeys(raw, CANT_SEE_KEYS, 'step');
		if (typeof raw.reason !== 'string' || !REASONS.has(raw.reason)) {
			throw new Error(`${STANDIN_MARK}: unknown reason ${JSON.stringify(raw.reason)}`);
		}
		return { kind: 'cant-see', reason: raw.reason as CantSeeReason };
	}
	throw new Error(`${STANDIN_MARK}: unknown step kind ${JSON.stringify(raw.kind)}`);
}

export function standInFromStorage(storage: Pick<Storage, 'getItem'> = sessionStorage): SignChecker {
	const raw = storage.getItem(STANDIN_KEY);
	if (raw === null) throw new Error(`${STANDIN_MARK}: missing ${STANDIN_KEY} in storage`);
	let parsed: unknown;
	try {
		parsed = JSON.parse(raw);
	} catch {
		throw new Error(`${STANDIN_MARK}: invalid JSON in ${STANDIN_KEY}`);
	}
	if (!isRecord(parsed) || !Array.isArray(parsed.script)) {
		throw new Error(`${STANDIN_MARK}: expected { script: [...] } in ${STANDIN_KEY}`);
	}
	assertOnlyKeys(parsed, PAYLOAD_KEYS, 'payload');
	const script = parsed.script.map(parseStep);
	let failStart: CheckerFailure | undefined;
	if (parsed.failStart !== undefined) {
		if (typeof parsed.failStart !== 'string' || !FAILURES.has(parsed.failStart)) {
			throw new Error(`${STANDIN_MARK}: unknown failStart ${JSON.stringify(parsed.failStart)}`);
		}
		failStart = parsed.failStart as CheckerFailure;
	}
	let loadMs: number | undefined;
	if (parsed.loadMs !== undefined) {
		if (typeof parsed.loadMs !== 'number' || !Number.isFinite(parsed.loadMs) || parsed.loadMs < 0 || parsed.loadMs > MAX_LOAD_MS) {
			throw new Error(`${STANDIN_MARK}: invalid loadMs ${JSON.stringify(parsed.loadMs)}`);
		}
		loadMs = parsed.loadMs;
	}
	return createStandInChecker(script, { failStart, loadMs });
}
