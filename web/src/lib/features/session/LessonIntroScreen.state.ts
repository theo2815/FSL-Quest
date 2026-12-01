import type { Header } from './main.ts';

export type LessonIntroState = {
	header: Header;
};

export type LessonIntroEvents = {
	onClose: () => void;
	/** "Start": the first sign card. */
	onStart: () => void;
};
