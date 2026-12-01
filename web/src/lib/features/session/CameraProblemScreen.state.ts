import type { Header } from './main.ts';

export type CameraProblemState = {
	header: Header;
	/** refused: the user or the device said no to the camera. missing: no camera was found (FR-46). */
	problem: 'refused' | 'missing';
};

export type CameraProblemEvents = {
	onClose: () => void;
	/** Ask for the camera again. */
	onTryAgain: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
