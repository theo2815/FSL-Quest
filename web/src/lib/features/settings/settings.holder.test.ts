import 'fake-indexeddb/auto';
import { beforeEach, expect, it, vi } from 'vitest';
import type { Best } from '#lib/core/rules/merge.ts';
import { FslDb } from '#lib/data/db.ts';
import { store } from '#lib/data/store.ts';
import { setLang, t } from '#lib/data/text.svelte.ts';
import common from '#shared/text/common.json';
import { createSettingsHolder } from './settings.holder.svelte.ts';

// The Settings holder (S2-19; F-018, F-025; FR-17, FR-18) for a guest, over the device store in memory. Each test
// starts from an empty database and English, as a fresh page does.
function holder() {
	const nav = { tab: vi.fn(), privacy: vi.fn() };
	return { h: createSettingsHolder({ online: () => true, nav }), nav };
}

const best: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-05T01:00:00.000Z' };

beforeEach(async () => {
	const db = new FslDb();
	await Promise.all([db.settings.clear(), db.best.clear()]);
	db.close();
	setLang('en');
});

it('changing the language stores it and changes the words at once', async () => {
	const { h } = holder();
	h.events.onLang('ceb');
	expect(h.state.lang).toBe('ceb');
	expect(t('nav.settings')).toBe(common['nav.settings'].ceb);
	await vi.waitFor(async () => expect((await store.settings.get())?.lang).toBe('ceb'));
});

it('changing the language leaves stars, points and best results as they were (FR-17)', async () => {
	await store.best.save('lesson-alphabet-1', best);
	holder().h.events.onLang('fil');
	await vi.waitFor(async () => expect((await store.settings.get())?.lang).toBe('fil'));
	expect(await store.best.all()).toEqual(new Map([['lesson-alphabet-1', best]]));
});

it('the settings state of a guest has no name and backup is on-phone', () => {
	expect(holder().h.state).toEqual({ lang: 'en', offline: false, backup: 'on-phone', teacher: false, tip: false });
});

it('a guest gets no log in event', () => {
	expect('onLogin' in holder().h.events).toBe(false);
});

it('the privacy row opens the read-only notice', () => {
	const { h, nav } = holder();
	h.events.onPrivacy();
	expect(nav.privacy).toHaveBeenCalledOnce();
});

it('settings: the Home event calls Nav.tab', () => {
	const { h, nav } = holder();
	h.events.onHome();
	expect(nav.tab).toHaveBeenCalledExactlyOnceWith('home');
});
