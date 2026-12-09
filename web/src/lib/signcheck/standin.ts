// Made-up camera result for tests and the camera build only (S3-09c adds the wall and the plant).
// Holds the marker FSLQ-STANDIN so a built file that accidentally pulls it in can be caught.
import type { SignId } from '#lib/core/ids.ts';
import {
	CheckerError,
	type CheckerFailure,
	type CheckerState,
	type SignChecker,
	type TryAnswer
} from './signchecker.ts';

export type StandInStep = TryAnswer;
export const STANDIN_MARK = 'FSLQ-STANDIN';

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
