import type { Lang } from '#lib/data/text.svelte.ts';

/** SCR-01 has nothing to show but the three languages: it works the same offline. */
export type LanguageState = Record<string, never>;

export type LanguageEvents = {
	/** One tap picks the text language and goes on (FR-15). It changes only the words, never the signs. */
	onPick: (lang: Lang) => void;
};
