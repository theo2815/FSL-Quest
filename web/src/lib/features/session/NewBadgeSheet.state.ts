import type { TextKey } from '#lib/data/text.svelte.ts';

export type NewBadgeState = {
	/** The badge just earned: its name and the rule that earns it (FR-58). */
	badge: { name: TextKey; rule: TextKey };
};

export type NewBadgeEvents = {
	/** "OK, got it", Esc, back or a tap outside: back to the summary. */
	onOk: () => void;
};
