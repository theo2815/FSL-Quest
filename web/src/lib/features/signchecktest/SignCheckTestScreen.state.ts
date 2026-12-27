import type { SignId } from '#lib/core/ids.ts';
import type { CheckerFailure, LiveCue, LiveFeed } from '#lib/signcheck/index.ts';
import type { Counts, Why } from './counts.ts';
import type { Outcome } from './outcome.ts';

// The Sign Check test page (sign-check-test-page): what the screen shows. In dev and study builds only.
export type SignCheckTestState = {
	/** idle: the camera is off, or on with no try yet. */
	phase: 'idle' | 'opening' | 'trying' | 'result' | 'problem';
	signs: readonly SignId[];
	letters: readonly SignId[];
	asked: SignId;
	sign: { name: string; photoSrc?: string };
	/** Of a result: null when it matched, else the checker's reason. */
	why: Why | null;
	/** Of a result: what it means, by the choice its own try was made with. */
	outcome: Outcome | null;
	failure: CheckerFailure | null;
	/** The next try is wrong on purpose, and the letter really signed (null: not picked). */
	wrong: boolean;
	signed: SignId | null;
	counts: Counts;
	copied: 'yes' | 'no' | null;
	/** Clear counts was tapped once: the next tap clears. */
	clearing: boolean;
	cameraOn: boolean;
	/** The live picture, in memory only (FR-42). */
	stream: MediaStream | null;
	feed: LiveFeed | null;
	cue: LiveCue;
};

export type SignCheckTestEvents = {
	onBack: () => void;
	onPick: (id: SignId) => void;
	onAgain: () => void;
	onNext: () => void;
	onTurnOff: () => void;
	onWrong: (on: boolean) => void;
	onSigned: (id: SignId | null) => void;
	onCopy: () => void;
	onClear: () => void;
};
