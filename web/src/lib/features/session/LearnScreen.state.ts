import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';

export type LearnState = {
	header: Header;
	/** Which card of the lesson's 3 to 5 (FR-27). The first card has no Back. */
	count: Count;
	sign: {
		/** The meaning in the text language, and in the other two (FR-19). */
		word: TextKey;
		others: readonly [TextKey, TextKey];
		/** What the signer box stands for ("Signer video: Thank you"). */
		box: TextKey;
		/** A letter that holds still is a photo: no half speed (FR-53). */
		photo?: boolean;
		/** "Also signed as", only where the FSL reviewer recorded a variant. */
		also?: boolean;
	};
	/** The video is loading, or is not on this device and the device is offline (FR-125). */
	media?: 'loading' | 'missing';
	/** Half speed is on (FR-132). */
	half?: boolean;
	/** The meaning in the other two languages is open. */
	open?: boolean;
	/** Back in a lesson left part-way: Bao welcomes the learner back (CH-11F). */
	resumed?: boolean;
};

export type LearnEvents = {
	onClose: () => void;
	/** The next card; the last card opens the quiz. */
	onNext: () => void;
	onBack: () => void;
	onHalf: () => void;
	onPause: () => void;
	/** Load the missing video again. */
	onTryAgain: () => void;
};
