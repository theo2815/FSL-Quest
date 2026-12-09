import type { SignId } from '#lib/core/ids.ts';

export type CheckerState = 'loading' | 'ready' | 'hands-seen';
export type CantSeeReason = 'no-hand' | 'partly-out' | 'too-dark' | 'too-far';
export type Hint = 'light' | 'distance' | 'slower';
export type CheckerFailure = 'load' | 'too-old' | 'stopped' | 'refused' | 'blocked' | 'missing' | 'in-use';

// No field names another sign (FR-41).
export type TryAnswer =
	| { kind: 'matched' }
	| { kind: 'not-matched'; hint: Hint }
	| { kind: 'cant-see'; reason: CantSeeReason };

export class CheckerError extends Error {
	constructor(readonly failure: CheckerFailure) {
		super(failure);
		this.name = 'CheckerError';
	}
}

export type SignChecker = {
	readonly state: CheckerState;
	readonly stream: MediaStream | null;
	onState(cb: (s: CheckerState) => void): () => void;
	// Rejects with a CheckerError.
	start(): Promise<void>;
	tryOnce(sign: SignId, windowMs: number): Promise<TryAnswer>;
	// Turns the camera off within a second (FR-54).
	stop(): void;
};

export type SignCheckerFactory = () => SignChecker;

export function createUnavailableChecker(): SignChecker {
	return {
		state: 'loading',
		stream: null,
		onState: () => () => {},
		start: () => Promise.reject(new CheckerError('load')),
		tryOnce: () => Promise.reject(new CheckerError('load')),
		stop: () => {}
	};
}
