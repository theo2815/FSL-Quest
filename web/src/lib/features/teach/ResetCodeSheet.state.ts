/** SCR-74's reset confirm says the same for every class: the old code stops, students stay, a new code comes (FR-74). */
export type ResetCodeState = Record<string, never>;

export type ResetCodeEvents = {
	/** "Keep this code", Esc, the back gesture or a tap outside: the safe choice. */
	onKeep: () => void;
	/** "Reset code" (FR-74). */
	onReset: () => void;
};
