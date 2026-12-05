import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header, RowSign } from './main.ts';

export type SignCheckReadyState = {
	header: Header;
	/** Which sign of the Sign Check. In a redo (SCR-62), `n` is the exam item's number and no count shows. */
	count: Count;
	/** The one sign asked for, by its name in the text language ("A", "Thank you"). Sign Check checks only this sign
	 * (FR-41). */
	sign: { id: SignId; word: string };
	/** Which try of this sign (FR-44). */
	tries: Count;
	/** A Challenge item of 2 or 3 signs in a row, in order (FR-34); `sign` is the one checked now. */
	row?: RowSign[];
};

export type SignCheckReadyEvents = {
	onClose: () => void;
	/** "Start": a try begins. */
	onStart: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
