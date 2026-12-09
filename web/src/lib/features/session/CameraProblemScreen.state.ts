import type { CheckerFailure } from '#lib/signcheck/index.ts';
import type { Header } from './main.ts';

export type CameraProblemState = {
	header: Header;
	/** refused: the user or the device said no. missing: no camera found (FR-46). in-use: another app or tab has it. blocked: blocked for good, so only Skip works. */
	problem: Extract<CheckerFailure, 'refused' | 'missing' | 'in-use' | 'blocked'>;
	/** missing on a phone: the phone line, not the webcam line (the website never sets it; the Android twin does). */
	phone?: true;
};

export type CameraProblemEvents = {
	onClose: () => void;
	/** Ask for the camera again. */
	onTryAgain: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
