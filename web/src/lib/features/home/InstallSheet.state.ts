/** SCR-42, website only (FR-121): the offline content while it downloads, once it is all here, or when it stopped. */
export type InstallState =
	| { status: 'downloading'; done: number; total: number }
	| { status: 'ready'; total: number }
	| { status: 'stopped' };

export type InstallEvents = {
	/** "Add to home screen": the browser's own install prompt follows. */
	onAdd: () => void;
	/** "Continue", once the content is ready. */
	onContinue: () => void;
	onTryAgain: () => void;
	/** "Not now", Esc, the back gesture or a tap outside. */
	onNotNow: () => void;
};
