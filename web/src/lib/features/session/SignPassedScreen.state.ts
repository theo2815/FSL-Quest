import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

export type SignPassedState = {
	header: Header;
	count: Count;
	/** The sign that was asked for, and only that one (FR-41). */
	sign: { id: SignId; word: string };
};

export type SignPassedEvents = {
	onClose: () => void;
	/** The next sign; after the last one, the lesson summary. */
	onNext: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
