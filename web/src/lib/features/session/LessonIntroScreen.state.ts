import type { Header } from './main.ts';

export type LessonIntroState = {
	header: Header;
	/** The lesson's own note from the content, in the text language; set, it replaces the app's FSL line. */
	note?: string;
};

export type LessonIntroEvents = {
	onClose: () => void;
	/** "Start": the first sign card. */
	onStart: () => void;
};
