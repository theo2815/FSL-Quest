import type { TextKey } from '#lib/data/text.svelte.ts';
import type { CourseId, ItemStatus } from './main.ts';

export type TeacherPassState = {
	/** The student's first and last name (FR-06). */
	student: string;
	/** The work: a class lesson, its name as typed (FR-20); or an assigned public lesson, by its course and number. */
	work: { kind: 'lesson'; title: string } | { kind: 'assigned'; course: CourseId; lesson: number };
	/** The camera item's sign. */
	sign: TextKey;
	/** Its result now: flagged "camera was wrong", not passed, or skipped (FR-110, FR-111), shown first (audit L1105). */
	status: ItemStatus;
	/** "I checked this sign in person" is ticked; "Pass" stays off until it is (FR-111). The app opens it unticked (OS-20). */
	checked: boolean;
	/** Offline: a pass changes the server and the student's record, so "Pass" is off and says why (FR-125). */
	offline: boolean;
};

export type TeacherPassEvents = {
	/** "Pass": the item counts as passed, and the record shows it came from the teacher (FR-111, FR-112). */
	onPass: () => void;
	/** "Cancel", Esc, the back gesture or a tap outside: the safe choice. */
	onCancel: () => void;
};
