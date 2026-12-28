import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import type { HandPoint } from './judge.ts';

export type CheckerState = 'loading' | 'ready' | 'hands-seen';
export type CantSeeReason = 'no-hand' | 'partly-out' | 'too-dark' | 'too-far';
// move: no part of a moving sign's move was seen.
export type Hint = 'light' | 'distance' | 'slower' | 'move';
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
	// Whether start() is loading files that were not on the device yet: that gets the longer limit (loadLimit below). A
	// checker with nothing to download leaves it out.
	downloading?(): boolean;
	tryOnce(sign: SignId, windowMs: number): Promise<TryAnswer>;
	// Turns the camera off within a second (FR-54), and closes every live feed.
	stop(): void;
	// Whether the browser's camera question may still be open: the load limit waits for the answer (FR-45).
	asking?(): boolean;
	// Whether the camera is, or may be, open now (FR-54). onCamera calls at each change of it or of asking, and when
	// downloading begins. A checker with no camera of its own leaves them out: its marks say on while it is started.
	cameraOn?(): boolean;
	onCamera?(cb: () => void): () => void;
	// Opt-in: only the learner camera run and the Sign Check test page (dev and study builds) open it, never the Accuracy
	// Test or the recorder (FR-129).
	openLive(): LiveFeed;
};

// The live feed (LH-2): what the signing screen draws while the learner signs. A closed set: no sign, no free string, no
// number but the ring, a drawing value never shown as text (FR-41, FR-52). A live part exported from index.ts is named
// Live*, so the Accuracy Test's wall (eslint.config.js) refuses it by name (FR-129).
// too-dark is also sent with no try running: the room is dark whatever the learner does (dark-room-message-1).
// move: a part of a moving sign's move is made. trail: where the fingertip that draws it just was, oldest first.
export type LiveSay = 'hold' | 'move' | CantSeeReason;
export type LiveCue = { readonly say: LiveSay | null; readonly seen: boolean; readonly corner: 'left' | 'right' };
export type LiveFrame = { readonly hand: readonly HandPoint[] | null; readonly aspect: number; readonly matching: boolean; readonly ring: number; readonly trail?: readonly HandPoint[] };
export type LiveFeed = { onFrame(cb: (f: LiveFrame) => void): () => void; onCue(cb: (c: LiveCue) => void): () => void; close(): void };

/** A feed that never calls back: for a checker with no live hand. */
export const NO_LIVE: LiveFeed = { onFrame: () => () => {}, onCue: () => () => {}, close: () => {} };

export type SignCheckerFactory = () => SignChecker;

/** Calls late once when start() takes longer than its limit: firstLoadLimitSeconds in all while files are downloaded for
 * the first time, else loadLimitSeconds, so a broken camera or checker is told soon (FR-45). The browser's camera question
 * stops the clock, and its answer starts it again from zero. Gives back the cancel. */
export function loadLimit(checker: SignChecker, n: Numbers['signCheck'], late: () => void): () => void {
	let timer: ReturnType<typeof setTimeout>;
	let asking = false;
	const begin = () => {
		timer = setTimeout(() => {
			if (!checker.downloading?.()) return late();
			timer = setTimeout(late, (n.firstLoadLimitSeconds - n.loadLimitSeconds) * 1000);
		}, n.loadLimitSeconds * 1000);
	};
	begin();
	const off = checker.onCamera?.(() => {
		const now = checker.asking?.() ?? false;
		if (asking === now) return;
		asking = now;
		clearTimeout(timer);
		if (!asking) begin();
	});
	return () => {
		off?.();
		clearTimeout(timer);
	};
}

export function createUnavailableChecker(): SignChecker {
	return {
		state: 'loading',
		stream: null,
		onState: () => () => {},
		start: () => Promise.reject(new CheckerError('load')),
		tryOnce: () => Promise.reject(new CheckerError('load')),
		stop: () => {},
		openLive: () => NO_LIVE
	};
}
