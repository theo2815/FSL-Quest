import type { Header } from './main.ts';

export type QuizResultState = {
	header: Header;
	/** The count of right answers is the quiz, never a sign score (FR-52). */
	right: number;
	total: number;
	/** How many right answers open Sign Check (60%, FR-30). */
	need: number;
	/** Passed: Sign Check opens, with the stars and the points (FR-55, FR-57). Not passed: Sign Check stays locked and
	 * the quiz can be tried again as often as wanted (FR-31). */
	passed?: { stars: 1 | 2 | 3; points: number };
};

export type QuizResultEvents = {
	onClose: () => void;
	/** Not passed: "Try the quiz again". */
	onRetry: () => void;
	/** Not passed: "Watch the signs again". */
	onReview: () => void;
	/** Passed: "Go to Sign Check". */
	onGo: () => void;
};
