import type { WorkName, WorkResult } from './main.ts';

export type ClassProgressState = {
	/** As typed (FR-20). */
	className: string;
	/** The results; none yet; getting the latest; or offline, the last copy saved on this device (FR-125). */
	status: 'ready' | 'none' | 'loading' | 'offline';
	/** Offline: when the copy shown was saved, as shown. */
	saved?: string;
	/** The class work, one column each: class lessons, assigned lessons, exams. Class work only, never a student's other lessons (NFR-15). */
	work: WorkName[];
	/** Each student's first and last name (FR-06) and one result per piece of work, in the order of `work` (FR-108). */
	students: { name: string; results: WorkResult[] }[];
};

export type ClassProgressEvents = {
	onBack: () => void;
	/** "Exam results" (SCR-88). */
	onExamResults: () => void;
	/** "Flags and camera items" (SCR-89). */
	onFlags: () => void;
	/** "1 Skipped (camera)" on a result: that student's skipped camera items in Flags and camera items (SCR-89), by the
	 * student's place in `students` and the work's place in `work`. */
	onSkipped: (student: number, work: number) => void;
	/** "Export grades" (SCR-92). */
	onExport: () => void;
	/** The class's other sections; "Work" is also the way forward when there are no results. */
	onWork: () => void;
	onStudents: () => void;
	onClassSettings: () => void;
	/** The main tabs. */
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
