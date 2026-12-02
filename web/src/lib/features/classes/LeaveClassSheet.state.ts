export type LeaveClassState = {
	/** The class name as typed (FR-20). */
	className: string;
};

export type LeaveClassEvents = {
	/** "Stay in class", Esc, the back gesture or a tap outside: the safe choice. */
	onStay: () => void;
	/** "Leave class" (FR-80). Needs internet: offline the class page has it off (SCR-53). */
	onLeave: () => void;
};
