import type { TextKey } from '#lib/data/text.svelte.ts';

export type CertificateState = {
	/** The top bar's title: the Final Quest that gave it, such as "Final Quest · FSL Alphabet". */
	title: TextKey;
	/** The user's name, as they confirmed it (FR-06). Shown as typed. */
	name: string;
	/** The course card's name (FR-62: one certificate per card). */
	card: TextKey;
	/** What the card covered. */
	covered: TextKey;
	/** The date it was given, already written in the text language by the app. */
	date: string;
};

export type CertificateEvents = {
	onClose: () => void;
	/** "Continue": back Home. */
	onContinue: () => void;
};
