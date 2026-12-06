import type { Header } from './main.ts';

export type LessonSummaryState = {
	header: Header;
	/** The lesson's number, as in "Lesson 1 done!". */
	lesson: number;
	/** A replay, or after a skip: nothing new. The stars shown are the best ones, which stay (FR-31, FR-57). */
	again?: boolean;
	/** Sign Check was passed (FR-32). */
	mastered?: boolean;
	stars: 1 | 2 | 3;
	/** The points this run added; left out, none (points count the best run, FR-56). */
	points?: number;
	/** The badges this run earned, in ready words (FR-58, F-022); left out, none. */
	badges?: readonly { name: string; rule: string }[];
	/** The names of the course cards this run opened (FR-59, F-061); left out, none. */
	cardsOpened?: readonly string[];
	/** The next lesson's name (ready words), and whether this run opened it or it was open already (FR-59). */
	next: string;
	opened?: boolean;
	/** The next lesson's island, when this new completion opened it: Bao hops, crosses there and welcomes the learner
	 * (FR-25, CH-11F). Left out, no crossing. `arrived`: the crossing already played for this completion (a revisit). */
	island?: { n: number; topic: string; arrived?: boolean };
};

export type LessonSummaryEvents = {
	onClose: () => void;
	/** "Continue": back to the quest map. */
	onContinue: () => void;
	/** "See the badge": the new badge sheet. */
	onSeeBadge: () => void;
};
