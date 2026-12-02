import type { TextKey } from '#lib/data/text.svelte.ts';

export type PracticeState = {
	/** Shows the offline chip (SCR-40, FR-125). */
	offline: boolean;
	/** The backup chip (SCR-41, FR-126). */
	backup: 'on-phone' | 'backed-up' | 'waiting';
	/** How many signs the user missed lately (FR-67). 0: the empty state stands where "Review my mistakes" would be. */
	mistakes: number;
	/** The finished lessons, to replay, in order, with their stars (FR-66, FR-57). A locked lesson is never here. */
	lessons: { name: TextKey; stars: 1 | 2 | 3 }[];
	/** Some lessons are still locked: a line says they show here once they open. */
	someLocked: boolean;
};

export type PracticeEvents = {
	/** "Review my mistakes": a practice set of the missed signs (SCR-37). */
	onReview: () => void;
	/** Mixed signs from the open lessons (FR-68). */
	onShuffle: () => void;
	/** Replay one lesson, by its place in `lessons`. */
	onReplay: (index: number) => void;
	onHome: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
