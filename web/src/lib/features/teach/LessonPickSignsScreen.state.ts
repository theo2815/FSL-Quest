import type { SignId } from '#lib/core/ids.ts';
import type { CourseId, PickSign, SignRef } from './main.ts';

export type LessonPickSignsState = {
	/**
	 * pick: 3 to 8 picked; few: fewer than 3, so "Next" is off and says why; full: 8 picked, the others are off;
	 * none: no sign matches the search word (FR-82).
	 */
	status: 'pick' | 'few' | 'full' | 'none';
	/** The search word, in any of the 3 languages; it stays in the field when nothing matches. */
	search: string;
	/** The app's own signs by course, the ones that match the search; signs the teacher has not unlocked too. */
	courses: { course: CourseId; signs: PickSign[] }[];
	/** The picked signs, in the order they were picked (the tray). Words too: a search can hide a picked sign's course. */
	picked: SignRef[];
};

export type LessonPickSignsEvents = {
	onBack: () => void;
	onSearch: (search: string) => void;
	/** A sign was ticked or unticked. */
	onPick: (sign: SignId, chosen: boolean) => void;
	/** "Next", to the order, the note and the due date. Off while fewer than 3 are picked. */
	onNext: () => void;
};
