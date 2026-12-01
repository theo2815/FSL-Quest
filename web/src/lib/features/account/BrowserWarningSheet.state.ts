/** SCR-08 shows one thing; its host decides when (a website guest, once: FR-127). */
export type BrowserWarningState = Record<string, never>;

export type BrowserWarningEvents = {
	onSignUp: () => void;
	/** "OK, got it", Esc, the back gesture or a tap outside. */
	onOk: () => void;
};
