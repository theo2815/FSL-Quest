export type AccountState = {
	/** The name shown on certificates and class lists (FR-06). A sample value; the words come from shared/text. */
	first: string;
	last: string;
	/** Offline (FR-125): saving the name and deleting need internet, so they are off and say so; log out still works. */
	offline: boolean;
	/** The backup chip (FR-126). */
	backup: 'backed-up' | 'waiting';
};

export type AccountEvents = {
	/** Back to Settings. */
	onBack: () => void;
	/** Only with a first name. */
	onSaveName: (name: { first: string; last: string }) => void;
	/** Opens the log out confirm, which warns first when results are not backed up (FR-09). */
	onLogOut: () => void;
	/** The "Privacy notice" row: the notice again (SCR-03, FR-14, OS-15). */
	onPrivacy: () => void;
	/** Opens the delete confirm (FR-11). */
	onDelete: () => void;
	onHome: () => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
