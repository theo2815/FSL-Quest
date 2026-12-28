import type { LangCode } from '#lib/core/ids.ts';
import { loadPaused } from '#lib/data/motion.svelte.ts';
import { requestPersistence } from '#lib/data/persist.ts';
import { store, storeMode, type StoreMode } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';

// The stored settings (FR-15, FR-17, FR-127). Refused or missing storage never blocks: the page works in memory.
const s = $state({ firstOpenDone: false, persisted: false, shown: [] as string[] });

/** Rejects while the stored settings cannot be read: a learner who already started is never taken for a new one. */
export async function loadSettings(): Promise<void> {
	const row = await store.settings.get();
	if (row?.lang) setLang(row.lang);
	loadPaused(row?.paused);
	s.firstOpenDone = row?.firstOpenDone ?? false;
	s.shown = row?.shown ?? [];
}

export function setTextLang(l: LangCode): void {
	setLang(l);
	void store.settings.save({ lang: l });
}

export const firstOpenDone = (): boolean => s.firstOpenDone;
export function markFirstOpen(): void {
	s.firstOpenDone = true;
	void store.settings.save({ firstOpenDone: true });
}

/** The reminders shown once on this device, by ID. */
export const wasShown = (id: string): boolean => s.shown.includes(id);
export function markShown(id: string): void {
	s.shown = [...s.shown, id];
	void store.settings.save({ shown: [...s.shown] });
}

/** Opens the store and reads the settings; rejects as loadSettings does. The keep-storage answer is not waited for: a browser may ask the user. */
export async function startDevice(): Promise<void> {
	await loadSettings();
	void requestPersistence().then((granted) => (s.persisted = granted));
}

export const storageInfo = (): { mode: StoreMode; persisted: boolean } => ({ mode: storeMode(), persisted: s.persisted });
/** FR-127: the browser may clear what this page saves. S2-19 reads it for the warning. */
export const browserMayClear = (): boolean => storeMode() === 'memory' || !s.persisted;
