/** SCR-08 shows one thing; its host decides when (a website guest, once: FR-127). */
export type BrowserWarningState = Record<string, never>;

export type BrowserWarningEvents = {
	/** Left out until accounts exist (S4): the words stay, the button is not drawn (audit answer 3). */
	onSignUp?: () => void;
	/** "OK, got it", Esc, the back gesture or a tap outside. */
	onOk: () => void;
};
