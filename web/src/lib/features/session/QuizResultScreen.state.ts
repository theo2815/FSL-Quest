import type { Header } from './main.ts';

export type QuizResultState = {
	header: Header;
	/** The count of right answers is the quiz, never a sign score (FR-52). */
	right: number;
	total: number;
	/** How many right answers open Sign Check (60%, FR-30). */
	need: number;
	/** Passed: Sign Check opens, with the stars and the points (FR-55, FR-57); a replay adds no points (FR-56), and a
	 * lesson with no camera step goes on to its results. Not passed: Sign Check stays locked and the quiz can be tried
	 * again as often as wanted (FR-31). */
	passed?: { stars: 1 | 2 | 3; points?: number };
	/** The end of a practice set (SCR-37, F-037, F-048): no stars, no points, no Sign Check (FR-69). `cleared`: signs
	 * that left "Review my mistakes" in this run; `left`: signs still in it. */
	practice?: { cleared: number; left: number };
};

export type QuizResultEvents = {
	onClose: () => void;
	/** Not passed: "Try the quiz again". */
	onRetry: () => void;
	/** Not passed: "Watch the signs again". */
	onReview: () => void;
	/** Passed: "Go to Sign Check", or "Continue" when the lesson has no camera step. */
	onGo: () => void;
	/** The end of a practice set: "Back to Practice". */
	onPracticeList?: () => void;
};
