import type { TextKey } from '#lib/data/text.svelte.ts';
import type { WorkName } from './main.ts';

/** A camera item to check: the student, the work, an exam item's number, the sign. Never a video or picture (FR-110). */
export type CameraItem = { student: string; work: WorkName; n?: number; sign: TextKey };

export type FlagsState = {
	/** "Camera was wrong" flags the students sent (FR-110), each with the date it was sent, as shown: shown first. */
	flags: (CameraItem & { date: string })[];
	/** Missed or skipped camera items, flagged or not (FR-111). */
	items: (CameraItem & { status: 'not-passed' | 'skipped' })[];
};

export type FlagsEvents = {
	/** Back to the class progress (SCR-87). */
	onBack: () => void;
	/** "Passed by teacher" on a row of `flags` or `items`, by its place there (SCR-90, FR-111). */
	onPass: (list: 'flags' | 'items', index: number) => void;
	/** On a skipped exam item, by its place in `items`: "Excuse" opens its confirm (SCR-88e), which leaves it out of the result (FR-100, OS-2). */
	onExcuse: (index: number) => void;
	/** On a skipped exam item: "Allow a redo" opens its confirm (SCR-88f), which gives the student only that item again (SCR-62, FR-100, OS-2). */
	onRedo: (index: number) => void;
	/** The class's other sections; Results is the current one. */
	onWork: () => void;
	onStudents: () => void;
	onClassSettings: () => void;
	/** The main tabs. */
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
