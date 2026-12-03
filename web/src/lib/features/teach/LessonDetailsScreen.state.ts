import type { TextKey } from '#lib/data/text.svelte.ts';

export type LessonDetailsState = {
	/**
	 * new: before it is published; published: students see it (FR-86); offline: publishing and saving need internet,
	 * and what the teacher picked stays on the screen (FR-125).
	 */
	status: 'new' | 'published' | 'offline';
	/** The lesson's name, as typed (FR-20). No requirement names this field (plan § Fields for AR-2). */
	name: string;
	/** The picked signs in the order students learn them (FR-83). */
	signs: TextKey[];
	/** How many students have a result. Above 0 the signs are locked; the note and the due date can still change (FR-86, Q-14). */
	results: number;
	/** The note to students, as typed, up to 500 characters (FR-84, FR-20). */
	note: string;
	/** The due date as the date field holds it (YYYY-MM-DD), or '' for none (FR-85). */
	due: string;
};

/** What the teacher typed, handed over with Publish, Save as draft and Save changes. */
export type LessonDetails = { name: string; note: string; due: string };

export type LessonDetailsEvents = {
	onBack: () => void;
	/** "Move up" (-1) or "Move down" (1) for the sign at `index` (FR-83). */
	onMove: (index: number, by: -1 | 1) => void;
	onPublish: (lesson: LessonDetails) => void;
	onSaveDraft: (lesson: LessonDetails) => void;
	/** Once published: the note and the due date changed. */
	onSave: (lesson: LessonDetails) => void;
	/** "Unpublish": opens its confirm (SCR-79d); only there does it hide the lesson from students, keeping their results (FR-86, OS-2). */
	onUnpublish: () => void;
};
