import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';

export type SigningState = {
	header: Header;
	count: Count;
	/** The one sign asked for (FR-41). */
	sign: TextKey;
	/** Which try of this sign (FR-44). */
	tries: Count;
	/** The signing window in whole seconds: what is left of it, and its length. The hold ring shows time, never a
	 * score (FR-52). */
	hold: { left: number; window: number };
	/** Too dark, or the hands are out of the frame: a plain message, and no try is used (FR-51). */
	noHands?: boolean;
};

export type SigningEvents = {
	onClose: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
