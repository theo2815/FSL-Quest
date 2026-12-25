import 'fake-indexeddb/auto';
import { beforeEach, expect, it, vi } from 'vitest';
import { FslDb } from '#lib/data/db.ts';
import { firstOpenDone, loadSettings } from '#lib/data/settings.svelte.ts';
import { store } from '#lib/data/store.ts';
import { lang, setLang } from '#lib/data/text.svelte.ts';
import { createOnboardingHolder } from './onboarding.holder.svelte.ts';

// The first-open holder (S2-19; F-010, F-018, F-025; FR-01, FR-15, FR-16) over the device store in memory. Each test
// starts from an empty database and English, as a fresh page does.
function holder() {
	const nav = { home: vi.fn(), language: vi.fn(), welcome: vi.fn() };
	return { h: createOnboardingHolder({ nav }), nav };
}

beforeEach(async () => {
	const db = new FslDb();
	await db.settings.clear();
	db.close();
	setLang('en');
	await loadSettings();
});

it('a first open goes to the language choice', () => {
	const { h, nav } = holder();
	h.start();
	expect(nav.language).toHaveBeenCalledOnce();
	expect(nav.home).not.toHaveBeenCalled();
});

it('after the first open is marked, start goes to home', async () => {
	await store.settings.save({ firstOpenDone: true });
	await loadSettings(); // as the layout does before a page draws
	const { h, nav } = holder();
	h.start();
	expect(nav.home).toHaveBeenCalledWith(true);
	expect(nav.language).not.toHaveBeenCalled();

	// Start learning, then a read that misses the write (storage refused it): Home stays Home.
	const again = holder();
	again.h.welcome.events.onStart();
	await store.settings.save({ firstOpenDone: false });
	again.h.start();
	expect(again.nav.language).not.toHaveBeenCalled();
});

it('picking a language stores it and goes to welcome', async () => {
	const { h, nav } = holder();
	h.start();
	h.language.events.onPick('fil');
	expect(lang()).toBe('fil');
	expect(nav.welcome).toHaveBeenCalledOnce();
	await vi.waitFor(async () => expect((await store.settings.get())?.lang).toBe('fil'));
});

it('Start learning marks the first open and goes home', async () => {
	const { h, nav } = holder();
	h.start();
	h.welcome.events.onStart();
	expect(firstOpenDone()).toBe(true);
	expect(nav.home).toHaveBeenCalledWith(true);
	await vi.waitFor(async () => expect((await store.settings.get())?.firstOpenDone).toBe(true));
});

it('welcome offers no log in event', () => {
	expect(Object.keys(holder().h.welcome.events)).toEqual(['onStart']);
	// Its offline state only says Log in needs the internet, so it is never drawn while there is no Log in.
	expect(holder().h.welcome.state).toEqual({ offline: false });
});

it('a stored language that is not en, fil or ceb falls back to en', async () => {
	const db = new FslDb();
	await db.settings.put({ key: 'app', lang: 'xx' });
	db.close();
	await loadSettings();
	const { h, nav } = holder();
	h.start();
	expect(lang()).toBe('en');
	expect(await store.settings.get()).toEqual({});
	expect(nav.language).toHaveBeenCalledOnce();
});
