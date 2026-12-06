import type { Lang } from '#lib/data/text.svelte.ts';

export type SettingsState = {
	/** The text language now (FR-17). It changes only the words; the signs stay FSL (FR-18). */
	lang: Lang;
	/** Shows the offline chip (SCR-40, FR-125). */
	offline: boolean;
	/** The backup chip (SCR-41, FR-126). */
	backup: 'on-phone' | 'backed-up' | 'waiting';
	/** Logged in: the user's name on the Account row. Left out, a guest: teacher mode is off and says why (F-34). */
	name?: string;
	/** Teacher mode is on (SCR-70, FR-12): no approval step. */
	teacher: boolean;
	/** The first-time tip, right after teacher mode is switched on (SCR-70). */
	tip: boolean;
};

export type SettingsEvents = {
	/** A text language picked. Nothing is lost (FR-17). */
	onLang: (lang: Lang) => void;
	/** The teacher mode switch, on or off (FR-12). */
	onTeacher: (on: boolean) => void;
	/** The Account row: name, log out, delete (SCR-39). */
	onAccount: () => void;
	/** A guest's "Log in or sign up": the privacy notice (SCR-03). Left out until accounts exist (S4): no button. */
	onLogin?: () => void;
	/** The "Privacy notice" row, for a guest and an account alike: the notice again (SCR-03, FR-14, OS-15). */
	onPrivacy: () => void;
	/** The tip's "Create your first class" (SCR-72). */
	onCreateClass: () => void;
	/** The tip's "Not now". */
	onNotNow: () => void;
	onHome: () => void;
	onPractice: () => void;
	onProgress: () => void;
};
