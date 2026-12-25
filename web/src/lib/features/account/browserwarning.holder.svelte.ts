// The browser warning holder (S2-29b; FR-127): SCR-08 opens once on Home for a website guest who has a saved result,
// never in the installed app. No sign-up event until accounts exist (S4, audit answer 3), so no sign-up button.
import type { Store } from '#lib/data/store.ts';

export function createBrowserWarningHolder(d: { store: Store }): { readonly open: boolean; readonly events: { onOk(): void }; load(): Promise<void> } {
	let open = $state(false);
	return {
		get open() {
			return open;
		},
		events: {
			onOk: () => {
				open = false;
				void d.store.settings.save({ browserWarned: true });
			}
		},
		async load() {
			const installed = globalThis.matchMedia?.('(display-mode: standalone)').matches ?? false;
			// Settings that cannot be read may say it was shown: it waits for the next visit.
			const row = await d.store.settings.get().catch(() => ({ browserWarned: true }));
			if (installed || row?.browserWarned) return;
			open = (await d.store.best.all()).size > 0;
		}
	};
}
