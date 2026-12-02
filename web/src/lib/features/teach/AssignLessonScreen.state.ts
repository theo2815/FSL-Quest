import type { CourseId } from './main.ts';

export type AssignLessonState = {
	/**
	 * pick: the first look; assigned: a lesson of this course is already given to the class, so it is off and says so;
	 * offline: assigning needs internet (FR-125).
	 */
	status: 'pick' | 'assigned' | 'offline';
	/** The course whose lessons are listed (FR-89). */
	course: CourseId;
	/** The course's lessons by number; `assigned` is the due date of one already given to this class, as shown. */
	lessons: { n: number; assigned?: string }[];
	/** The lesson picked so far, by number. */
	lesson?: number;
	/** The due date as the date field holds it (YYYY-MM-DD), or '' for none (FR-89). */
	due: string;
};

export type AssignLessonEvents = {
	onBack: () => void;
	/** Another course was picked: its lessons are listed. */
	onCourse: (course: CourseId) => void;
	/** "Assign" (FR-89). Off while offline. */
	onAssign: (lesson: number | undefined, due: string) => void;
};
