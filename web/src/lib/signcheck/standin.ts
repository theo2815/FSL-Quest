// Made-up camera result for tests and the camera build only (S3-09c adds the wall and the plant).
// Holds the marker FSLQ-STANDIN so a built file that accidentally pulls it in can be caught.
import type { SignId } from '#lib/core/ids.ts';
import {
	CheckerError,
	NO_LIVE,
	type CantSeeReason,
	type CheckerFailure,
	type CheckerState,
	type Hint,
	type SignChecker,
	type TryAnswer
} from './signchecker.ts';

export type StandInStep = TryAnswer;
export const STANDIN_MARK = 'FSLQ-STANDIN';
export const STANDIN_KEY = 'fslq.standin';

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

const copyStep = (step: StandInStep): StandInStep => {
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
	const steps = script.map(copyStep);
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
			return Promise.resolve(copyStep(steps[nextStep++]));
		},
		// The live feed is scripted by LH-3; till then it never calls back.
		openLive: () => NO_LIVE,
		stop() {
			stops += 1;
			startEpoch += 1;
			clearPending();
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

function parseStep(raw: unknown): StandInStep {
	if (!isRecord(raw)) throw new Error(`${STANDIN_MARK}: each step must be an object`);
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
