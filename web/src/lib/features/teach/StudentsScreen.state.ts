export type StudentsState = {
	/** As typed (FR-20). */
	className: string;
	/** The join code, shown with "Copy code" while nobody has joined. */
	code: string;
	/** How many pieces of class work the class has. */
	work: number;
	/**
	 * Each student's first and last name (FR-06), the date they joined, as shown, and how many pieces of class work they
	 * have done. Only class work, never their other progress (NFR-15).
	 */
	students: { name: string; joined: string; done: number }[];
};

export type StudentsEvents = {
	onBack: () => void;
	/** "Copy code", on the empty list. */
	onCopy: () => void;
	/** "Remove" on a student's row, by its place in `students`: the confirm (SCR-76, FR-76). */
	onRemove: (index: number) => void;
	/** The section links: SCR-73, SCR-87, SCR-91. */
	onWork: () => void;
	onResults: () => void;
	onClassSettings: () => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
