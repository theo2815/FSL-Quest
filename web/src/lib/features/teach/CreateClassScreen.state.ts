export type CreateClassState = {
	/** type: the first look; empty: "Create" was tapped with no name (NFR-33); offline: creating needs internet (FR-125). */
	status: 'type' | 'empty' | 'offline';
	/** The name typed so far, kept offline. Shown to students as typed (FR-20). */
	name: string;
};

export type CreateClassEvents = {
	onBack: () => void;
	/** "Create" (FR-70): the class gets its own code. Off while offline. */
	onCreate: (name: string) => void;
};
