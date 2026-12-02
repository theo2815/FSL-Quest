/** One student's attempts at the exam (FR-104, NFR-42, NFR-43). */
export type ExamStudent = {
	/** First and last name (FR-06). */
	name: string;
	/** Attempts that count, never more than allowed (FR-94). */
	attempts: number;
	/** Attempts that arrived beyond those allowed, from a second offline device: kept, not counted (NFR-43). */
	extra: number;
	/** The best counted attempt as items right; none before a first attempt (FR-104). */
	best?: { right: number; total: number };
	/** Camera items skipped in the best attempt, each "Skipped (camera)" until the teacher looks (FR-99, FR-100). */
	skipped: number;
	/** An attempt started in time but reached the server after the close time: it counts (NFR-42). */
	late: boolean;
};

export type ExamResultsState = {
	/** The exam's name, as typed (FR-20). */
	title: string;
	/** Closed, with its attempts; or not open yet, so no attempts. */
	status: 'closed' | 'not-open';
	/** When it closed, or when it opens; Philippine time, as shown. */
	date: string;
	/** Attempts each student may make (FR-94). */
	allowed: number;
	students: ExamStudent[];
};

export type ExamResultsEvents = {
	/** Back to the class progress (SCR-87). */
	onBack: () => void;
	/** "Open" on a student's row, by its place in `students`: one attempt or the extra attempts (a sheet, NFR-44). */
	onOpen: (index: number) => void;
	/** "Edit exam" (SCR-83). */
	onEditExam: () => void;
	/** "Flags and camera items" (SCR-89). */
	onFlags: () => void;
	/** The class's other sections; Results is the current one. */
	onWork: () => void;
	onStudents: () => void;
	onClassSettings: () => void;
	/** The main tabs. */
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
