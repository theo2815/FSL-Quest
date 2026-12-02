/** SCR-66: shown once on Home, the next time the device is online after a teacher removed the student (FR-76, Q-27). */
export type RemovedNoticeState = {
	/** The class name as typed (FR-20). */
	className: string;
};

export type RemovedNoticeEvents = {
	/** "OK, got it", Esc, the back gesture or a tap outside. */
	onOk: () => void;
	/** "Join another class" (SCR-50). */
	onJoin: () => void;
};
