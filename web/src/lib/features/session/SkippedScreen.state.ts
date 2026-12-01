import type { Header } from './main.ts';

export type SkippedState = {
	header: Header;
	/** The lesson's number, as in "Lesson 1: Completed". */
	lesson: number;
};

export type SkippedEvents = {
	onClose: () => void;
	/** "Continue": the lesson summary. */
	onContinue: () => void;
};
