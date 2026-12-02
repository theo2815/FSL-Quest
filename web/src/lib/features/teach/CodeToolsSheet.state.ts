export type CodeToolsState = {
	/** The 6-character join code (FR-72, FR-73). */
	code: string;
	/** Whether new students can join with it (FR-75). Off: struck through and said in words. */
	codeOn: boolean;
	/** Offline: the switch and "Reset code" change the server, so they are off and say why (FR-125). */
	offline: boolean;
};

export type CodeToolsEvents = {
	/** "Copy code" (FR-73): works offline too. */
	onCopy: () => void;
	/** The "Let new students join" switch (FR-75). */
	onSwitch: (on: boolean) => void;
	/** "Reset code": its confirm (FR-74). */
	onReset: () => void;
	/** "Done", Esc, the back gesture or a tap outside. */
	onDone: () => void;
};
