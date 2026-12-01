import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';

export type SignCheckReadyState = {
	header: Header;
	/** Which sign of the Sign Check. */
	count: Count;
	/** The one sign asked for, by its name in the text language ("A", "Thank you"). Sign Check checks only this sign
	 * (FR-41). */
	sign: TextKey;
	/** Which try of this sign (FR-44). */
	tries: Count;
};

export type SignCheckReadyEvents = {
	onClose: () => void;
	/** "Start": a try begins. */
	onStart: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
