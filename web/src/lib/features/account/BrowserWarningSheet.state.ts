/** SCR-08 shows one thing; its host decides when (a website guest, once: FR-127). */
export type BrowserWarningState = Record<string, never>;

export type BrowserWarningEvents = {
	/** Left out until accounts exist (S4): no button, and the instruction no longer asks to sign up (audit answer 3; s2-19-fix). */
	onSignUp?: () => void;
	/** "OK, got it", Esc, the back gesture or a tap outside. */
	onOk: () => void;
};
