import type { TextKey } from '#lib/data/text.svelte.ts';
import type { CheckerFailure } from '#lib/signcheck/index.ts';
import type { Header } from './main.ts';

export type CheckerLoadingState = {
	header: Header;
	/** load: not ready in time (loadLimit in signcheck); too-old: this browser cannot run the checker,
	 * so only Skip works; stopped: the checker stopped. In every case the camera is off and "Skip for now" is the main
	 * button (FR-45). */
	failed?: Extract<CheckerFailure, 'load' | 'too-old' | 'stopped'>;
	/** The files are downloaded for the first time, which can take a minute or two; not used once failed. */
	downloading?: true;
};

export const failedKey: Record<NonNullable<CheckerLoadingState['failed']>, TextKey> = {
	load: 's18b.failed.load',
	'too-old': 's18b.failed.tooold',
	stopped: 's18b.failed.stopped'
};

export type CheckerLoadingEvents = {
	onClose: () => void;
	/** Failed: load the sign check again. */
	onTryAgain: () => void;
	/** "Skip for now", which works while it loads too (FR-45). */
	onSkip: () => void;
};
