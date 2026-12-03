import type { TextKey } from '#lib/data/text.svelte.ts';

type Result = { right: number; total: number };

/**
 * One student's attempt, opened from SCR-88 (NFR-44): its result, the device's start and end times and the time the
 * server got it, late or not (NFR-42), and its missed or skipped camera items. Or the attempts that came from more
 * than one device: which count, and which is extra (NFR-43, FR-104). Times are Philippine time, as shown.
 */
export type AttemptState =
	| {
			kind: 'one';
			/** First and last name (FR-06). */
			student: string;
			/** This attempt's number, of the attempts allowed (FR-94). */
			n: number;
			allowed: number;
			result: Result;
			started: string;
			ended: string;
			received: string;
			/** Started in time, reached the server after the close time: it still counts (NFR-42). */
			late: boolean;
			/** The camera items to decide on: not passed, or "Skipped (camera)" (FR-100, FR-111). */
			items: { n: number; sign: TextKey; status: 'not-passed' | 'skipped' }[];
	  }
	| {
			kind: 'extra';
			student: string;
			/** How many devices the attempts came from. */
			phones: number;
			allowed: number;
			/** In the order they started; the earliest allowed ones count, the best of those is the result. */
			attempts: { device: string; started: string; result: Result; counted: 'counted' | 'best' | 'not-counted' }[];
	  };

export type AttemptEvents = {
	/** "Passed by teacher" on a not passed item, by its place in `items` (SCR-90, FR-111). */
	onPass: (index: number) => void;
	/** "Excuse" on a skipped item: its confirm (SCR-88e), which leaves it out of the result (FR-100, OS-2). */
	onExcuse: (index: number) => void;
	/** "Allow a redo" on a skipped item: its confirm (SCR-88f), which gives the student only that item again (SCR-62, FR-100, OS-2). */
	onRedo: (index: number) => void;
	/** "Done", Esc, the back gesture or a tap outside. */
	onDone: () => void;
};
