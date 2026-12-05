export type CertificateState = {
	/** The top bar's title: the Final Quest that gave it, such as "Final Quest · FSL Alphabet". */
	title: string;
	/** The user's name, as they confirmed it (FR-06). Shown as typed. */
	name: string;
	/** The course card's name (FR-62: one certificate per card). */
	card: string;
	/** What the card covered. */
	covered: string;
	/** The date it was given, already written in the text language by the app. */
	date: string;
};

export type CertificateEvents = {
	onClose: () => void;
	/** "Continue": back Home. */
	onContinue: () => void;
};
