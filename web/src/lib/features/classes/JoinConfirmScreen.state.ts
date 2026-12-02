export type JoinConfirmState = {
	/** The class name as the teacher typed it, never translated (FR-20, FR-79). */
	className: string;
	/** The teacher's name (FR-79). */
	teacher: string;
};

export type JoinConfirmEvents = {
	onBack: () => void;
	onJoin: () => void;
	/** Not joined (FR-79). */
	onCancel: () => void;
};
