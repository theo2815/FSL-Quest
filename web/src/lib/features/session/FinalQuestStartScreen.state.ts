import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Header } from './main.ts';

export type FinalQuestStartState = {
	header: Header;
	/** The course card's name, such as "FSL Alphabet". */
	card: TextKey;
	/** How many items: 15 to 20 (FR-128). */
	items: number;
	/** How many must pass: 80% of the items (FR-37), worked out before this screen. */
	pass: number;
	/** A guest is told now that the certificate needs an account (FR-63). */
	guest?: boolean;
};

export type FinalQuestStartEvents = {
	onClose: () => void;
	/** "Start": the first item. */
	onStart: () => void;
	/** A guest's "Sign up with Google": the privacy notice (SCR-03). Left out until accounts exist (S4): no button. */
	onSignUp?: () => void;
};
