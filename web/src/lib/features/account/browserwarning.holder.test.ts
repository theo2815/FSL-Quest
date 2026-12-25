import 'fake-indexeddb/auto';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import type { Best } from '#lib/core/rules/merge.ts';
import { createStore, type Store } from '#lib/data/store.ts';
import { createBrowserWarningHolder } from './browserwarning.holder.svelte.ts';

// The browser warning holder (S2-29b; FR-127): SCR-08 opens once on Home for a website guest who has a saved result,
// never in the installed app, and has no sign-up button until accounts exist (S4, audit answer 3). That the install
// sheet waits while it is open is tested in home/install.holder.test.ts (a feature never imports another).
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' };
let standalone = false;

beforeEach(() => {
	standalone = false;
	vi.stubGlobal('matchMedia', (q: string) => ({ matches: q === '(display-mode: standalone)' && standalone }));
});
afterEach(() => vi.unstubAllGlobals());

async function loaded(store: Store) {
	const h = createBrowserWarningHolder({ store });
	await h.load();
	return h;
}
async function withResult() {
	const store = createStore();
	await store.best.save('alphabet-l1', done);
	return store;
}

it('no warning before any result is saved', async () => {
	expect((await loaded(createStore())).open).toBe(false);
});

it('the warning opens once a result exists in a plain browser tab', async () => {
	expect((await loaded(await withResult())).open).toBe(true);
});

it('the warning never opens in an installed app (display-mode standalone)', async () => {
	standalone = true;
	expect((await loaded(await withResult())).open).toBe(false);
});

it('OK, got it stores that it was shown and it never opens again', async () => {
	const store = await withResult();
	const h = await loaded(store);
	h.events.onOk();
	expect(h.open).toBe(false);
	await vi.waitFor(async () => expect((await store.settings.get())?.browserWarned).toBe(true));
	expect((await loaded(store)).open).toBe(false);
});

it('settings that cannot be read bring no warning and no error', async () => {
	const store = await withResult();
	vi.spyOn(store.settings, 'get').mockRejectedValue(new DOMException('lost', 'UnknownError'));
	expect((await loaded(store)).open).toBe(false);
});

it('the warning has no sign-up event', async () => {
	expect(Object.keys((await loaded(await withResult())).events)).toEqual(['onOk']);
});
