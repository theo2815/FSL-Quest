import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

export type SignPassedState = {
	header: Header;
	count: Count;
	/** The sign that was asked for, and only that one (FR-41). */
	sign: { id: SignId; word: string };
	/** The camera now: it runs on after a pass until Next or Skip, and its mark shows only while it does (FR-54). */
	camera: 'on' | 'off';
};

export type SignPassedEvents = {
	onClose: () => void;
	/** The next sign; after the last one, the lesson summary. */
	onNext: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
