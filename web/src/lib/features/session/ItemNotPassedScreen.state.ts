import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

export type ItemNotPassedState = {
	header: Header;
	/** Which item of the run. */
	count: Count;
	/** The sign of the item, to practise after the run (FR-41: only the sign that was asked). */
	sign: { id: SignId; word: string };
	/** The FSL reviewer's tip for the sign; left out until the reviewer has written it, and then no tip row shows. */
	tip?: string;
};

export type ItemNotPassedEvents = {
	onClose: () => void;
	/** "Next": the next item. */
	onNext: () => void;
};
