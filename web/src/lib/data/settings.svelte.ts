import type { LangCode } from '#lib/core/ids.ts';
import { loadPaused } from '#lib/data/motion.svelte.ts';
import { requestPersistence } from '#lib/data/persist.ts';
import { store, storeMode, type StoreMode } from '#lib/data/store.ts';
import { LANGS, setLang } from '#lib/data/text.svelte.ts';

// The stored settings (FR-15, FR-17, FR-127). Refused or missing storage never blocks: the page works in memory.
const s = $state({ firstOpenDone: false, persisted: false });

/** The ?lang=fil shortcut: it picks the language for this page and is not saved. shortcut: until S2-10b removes it. */
export function applyUrlLang(search: string): void {
	const asked = /[?&]lang=([^&#]*)/.exec(search)?.[1];
	if (LANGS.includes(asked as LangCode)) setLang(asked as LangCode);
}

export async function loadSettings(): Promise<void> {
	const row = await store.settings.get();
	if (row?.lang) setLang(row.lang);
	loadPaused(row?.paused);
	s.firstOpenDone = row?.firstOpenDone ?? false;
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

/** Opens the store and reads the settings. The keep-storage answer is not waited for: a browser may ask the user. */
export async function startDevice(): Promise<void> {
	await loadSettings();
	void requestPersistence().then((granted) => (s.persisted = granted));
}

export const storageInfo = (): { mode: StoreMode; persisted: boolean } => ({ mode: storeMode(), persisted: s.persisted });
/** FR-127: the browser may clear what this page saves. S2-19 reads it for the warning. */
export const browserMayClear = (): boolean => storeMode() === 'memory' || !s.persisted;
