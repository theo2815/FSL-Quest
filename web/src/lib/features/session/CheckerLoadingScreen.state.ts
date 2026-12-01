import type { Header } from './main.ts';

export type CheckerLoadingState = {
	header: Header;
	/** The sign check did not get ready in 10 seconds, or stopped: the third camera failure (FR-45). Then the camera
	 * is off, and "Skip for now" is the main button. */
	failed?: boolean;
};

export type CheckerLoadingEvents = {
	onClose: () => void;
	/** Failed: load the sign check again. */
	onTryAgain: () => void;
	/** "Skip for now", which works while it loads too (FR-45). */
	onSkip: () => void;
};
