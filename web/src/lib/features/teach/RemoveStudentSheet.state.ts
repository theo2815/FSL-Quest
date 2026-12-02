export type RemoveStudentState = {
	/** The student's first and last name (FR-06). */
	name: string;
	/** Offline: removing changes the server, so "Remove" is off and says why (FR-125). */
	offline: boolean;
};

export type RemoveStudentEvents = {
	/** "Keep in class", Esc, the back gesture or a tap outside: the safe choice. */
	onKeep: () => void;
	/** "Remove" (FR-76). Off while offline. */
	onRemove: () => void;
};
