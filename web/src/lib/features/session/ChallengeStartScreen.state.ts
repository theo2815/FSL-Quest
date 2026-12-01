import type { Header } from './main.ts';

export type ChallengeStartState = {
	header: Header;
	/** How many items: 8 to 10 (FR-128). */
	items: number;
};

export type ChallengeStartEvents = {
	onClose: () => void;
	/** "Start": the first item. */
	onStart: () => void;
};
