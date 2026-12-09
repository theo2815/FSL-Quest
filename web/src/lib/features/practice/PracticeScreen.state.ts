import type { LessonId } from '#lib/core/ids.ts';

export type PracticeState = {
	/** Shows the offline chip (SCR-40, FR-125). */
	offline: boolean;
	/** The backup chip (SCR-41, FR-126). */
	backup: 'on-phone' | 'backed-up' | 'waiting';
	/** How many signs the user missed lately (FR-67). 0: an empty state instead of "Review my mistakes". */
	mistakes: number;
	/** The open lessons, to replay, in order, with their stars (FR-66, FR-57); no stars: not played yet (F-023). A locked
	 * lesson is never here. */
	lessons: { id: LessonId; name: string; stars?: 1 | 2 | 3 }[];
	/** Some lessons are still locked: a line says they show here once they open. */
	someLocked: boolean;
	/** Lessons whose quiz is passed and whose Sign Check is not: "Do Sign Check" is offered (FR-134). Empty: the section is not drawn. */
	signCheck: { id: LessonId; name: string }[];
};

export type PracticeEvents = {
	/** "Review my mistakes": a practice set of the missed signs (SCR-37). */
	onReview: () => void;
	/** Mixed signs from the open lessons (FR-68). */
	onShuffle: () => void;
	/** Replay one lesson, by its ID. */
	onReplay: (id: LessonId) => void;
	/** "Do Sign Check" on a lesson of the Sign Check later list (FR-134). */
	onSignCheckLater: (id: LessonId) => void;
	onHome: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
