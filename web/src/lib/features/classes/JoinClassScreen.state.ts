export type JoinClassState = {
	/**
	 * type: the field. wrong: a wrong code and a code that is off get the same message (FR-75). wait: 10 wrong codes in
	 * an hour, the field is off for 1 hour (NFR-21). guest: sign up first, progress kept (FR-78). offline: joining
	 * needs internet (FR-125).
	 */
	status: 'type' | 'wrong' | 'wait' | 'guest' | 'offline';
	/** The code typed so far: 6 letters and numbers, none of 0, O, 1, I or L (FR-72). A sample value. */
	code: string;
};

export type JoinClassEvents = {
	onBack: () => void;
	/** The typed code, to check with the server. */
	onNext: (code: string) => void;
	/** A guest: to sign-up (SCR-03), then back here. */
	onSignUp: () => void;
	onNotNow: () => void;
	/** Too many wrong codes: back to Home. */
	onHome: () => void;
};
