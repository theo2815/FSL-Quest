import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';

export type ItemNotPassedState = {
	header: Header;
	/** Which item of the run. */
	count: Count;
	/** The sign of the item, to practise after the run (FR-41: only the sign that was asked). */
	sign: TextKey;
};

export type ItemNotPassedEvents = {
	onClose: () => void;
	/** "Next": the next item. */
	onNext: () => void;
};
