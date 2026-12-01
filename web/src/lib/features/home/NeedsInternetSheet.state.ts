/** SCR-40 shows one thing: an action that needs internet, tried offline, says so instead of failing (FR-125). */
export type NeedsInternetState = Record<string, never>;

export type NeedsInternetEvents = {
	/** "OK, got it", Esc, the back gesture or a tap outside. */
	onOk: () => void;
};
