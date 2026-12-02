/** SCR-39's delete confirm shows one thing: what deleting does, before it is done (FR-11, NFR-16, NFR-17). */
export type DeleteAccountState = Record<string, never>;

export type DeleteAccountEvents = {
	/** "Keep my account", the main button; also Esc, the back gesture or a tap outside. */
	onKeep: () => void;
	/** Deletes the account. It cannot be undone. */
	onDelete: () => void;
};
