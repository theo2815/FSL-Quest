export type HandInState = {
	/** The exam's items with no answer yet, and all its items (FR-98). */
	unanswered: number;
	total: number;
};

export type HandInEvents = {
	/** "Keep going", Esc, the back gesture or a tap outside: back to the item, the timer still running. */
	onStay: () => void;
	/** "Hand in now": the answers given so far are handed in (SCR-57). */
	onHandIn: () => void;
};
