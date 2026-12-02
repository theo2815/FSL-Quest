import type { TeachWork } from './main.ts';

export type TeachClassState = {
	/** As typed (FR-20). */
	className: string;
	/** The 6-character join code (FR-72, FR-73). */
	code: string;
	/** Whether new students can join with it (FR-75). */
	codeOn: boolean;
	/** Offline: the teacher can look and copy the code; what changes the server is off and says why (FR-125). */
	offline: boolean;
	/** Class lessons, assigned public lessons and exams, in order. Empty: a just-made class, with the first-time tip. */
	work: TeachWork[];
};

export type TeachClassEvents = {
	onBack: () => void;
	/** "Copy code": works offline too. */
	onCopy: () => void;
	/** SCR-74. */
	onCodeTools: () => void;
	/** A piece of work, by its place in `work`: its builder or its results. */
	onOpenWork: (index: number) => void;
	/** SCR-78. */
	onNewLesson: () => void;
	/** SCR-81. */
	onAssign: () => void;
	/** SCR-82. */
	onNewExam: () => void;
	/** SCR-92. */
	onExport: () => void;
	/** The section links: SCR-75, SCR-87, SCR-91. */
	onStudents: () => void;
	onResults: () => void;
	onClassSettings: () => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
