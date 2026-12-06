// The offline holder (S2-29b; F-050, FR-120, FR-125): until the worker reports every file saved, a stop other than
// Lesson 1 (whose files come with the site) needs internet once while the device is offline. Tapping one opens SCR-40.
import type { Content } from '#lib/core/content.ts';
import { CARDS, cardStops } from '#lib/core/unlock.ts';
import { watchWorker, type OfflineProgress } from './install.holder.svelte.ts';
import type { NeedsInternetEvents, NeedsInternetState } from './NeedsInternetSheet.state.ts';

export function createOfflineHolder(d: { content: Content; online: () => boolean }): {
	needsInternet(stopId: string): boolean;
	readonly sheet: NeedsInternetState | null;
	openSheet(): void;
	readonly events: NeedsInternetEvents;
	start(): () => void;
} {
	const lesson1 = cardStops(d.content, CARDS[0])[0]?.id;
	let progress = $state<OfflineProgress>();
	let sheet = $state<NeedsInternetState | null>(null);
	// No answer from the worker yet counts as not saved.
	// shortcut: after the worker slept, its first answer restarts at 0 of N until it recounts, so a saved stop can say it
	// needs internet for a moment; harmless while S2 has no media (N is 0), fix with the worker when media lands.
	const saved = $derived(progress !== undefined && !progress.stopped && progress.done >= progress.total);
	return {
		needsInternet: (stopId) => !d.online() && !saved && stopId !== lesson1,
		get sheet() {
			return sheet;
		},
		openSheet: () => (sheet = { what: 'lesson' }),
		events: { onOk: () => (sheet = null) },
		start: () => watchWorker((p) => (progress = p))
	};
}
