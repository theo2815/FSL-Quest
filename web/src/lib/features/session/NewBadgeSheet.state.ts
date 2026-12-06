export type NewBadgeState = {
	/** The badges just earned, one row each: name and the rule that earns it, in ready words (FR-58, F-022). */
	badges: readonly { name: string; rule: string }[];
};

export type NewBadgeEvents = {
	/** "OK, got it", Esc, back or a tap outside: back to the summary. */
	onOk: () => void;
};
