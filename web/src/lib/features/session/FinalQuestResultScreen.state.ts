import type { Count, Header } from './main.ts';

export type FinalQuestResultState = {
	header: Header;
	/** Passed at 80% of the items (FR-37), worked out before this screen. */
	passed: boolean;
	/** The items passed, of all of them. A skipped camera item counts as not passed (FR-38). */
	items: Count;
	/** How many must pass, said when it was not passed. */
	need: number;
	/** The skipped camera items, said when it was not passed; left out, none. */
	skipped?: number;
	/** The points this run added (FR-55, FR-56); left out, none. */
	points?: number;
	/** The badges this run earned, in ready words (FR-58, F-022): two may come at once; left out, none. */
	badges?: readonly { name: string; rule: string }[];
	/** A guest: the certificate needs an account, said in place of the certificate line (FR-63). */
	guest?: boolean;
};

export type FinalQuestResultEvents = {
	onClose: () => void;
	/** "See my certificate": the certificate (SCR-32), or for a guest the sign-up step (SCR-33). */
	onCertificate: () => void;
	/** "Try again": the Final Quest from the start; the best result stays (FR-31). */
	onTryAgain: () => void;
	/** "Review my mistakes": Practice (SCR-36). */
	onReview: () => void;
	/** "Back to the map". */
	onMap: () => void;
};
