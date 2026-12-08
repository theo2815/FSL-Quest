import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

export type LearnState = {
	header: Header;
	/** Which card of the lesson's 3 to 5 (FR-27). The first card has no Back. */
	count: Count;
	sign: {
		id: SignId;
		/** The meaning in the text language, and in the other two (FR-19). */
		word: string;
		others: readonly [string, string];
		/** What the signer box stands for ("Signer video: Thank you"). */
		box: string;
		/** A letter that holds still (or a sign with only a photo) shows no half speed (FR-53, FR-132). */
		photo?: boolean;
		/** The photo's path when one exists (e.g. "media/alphabet/a.webp"). */
		photoSrc?: string;
		/** "Also signed as", only where the FSL reviewer recorded a variant. */
		also?: string;
		/** The how-to lines: the handshape, where, and the movement. */
		howTo: readonly [string, string, string];
		/** The common mistake. */
		mistake: string;
		/** The FSL reviewer's tip, where written. */
		tip?: string;
		/** The video's address, where there is one. */
		video?: string;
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
