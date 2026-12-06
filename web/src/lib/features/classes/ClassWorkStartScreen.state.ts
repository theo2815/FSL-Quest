import type { CourseId } from './main.ts';

export type ClassWorkStartState = {
	/** The class name as typed (FR-20). */
	className: string;
	/** A date as it is shown, such as "Dec 5" (FR-85, FR-89).
	 * A sample value until S5: the class screens' state holders fill it with dateTimeWords. */
	due: string;
} & (
	| {
			/** A class lesson: the teacher's note first, then the usual lesson from the picked signs (FR-84, FR-88). */
			kind: 'lesson';
			/** The lesson's name and the note as the teacher typed them (FR-20). */
			title: string;
			note?: string;
			/** How many signs the teacher picked (FR-82). */
			signs: number;
	  }
	| {
			/** An assigned public lesson: it opens even when locked on the student's own map, and counts for both (FR-90). */
			kind: 'assigned';
			course: CourseId;
			lesson: number;
	  }
);

export type ClassWorkStartEvents = {
	/** Back to the class page. */
	onClose: () => void;
	/** The lesson's first sign card (SCR-12). */
	onStart: () => void;
};
