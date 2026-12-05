import 'fake-indexeddb/auto';
import { afterEach, describe, expect, it, vi } from 'vitest';

// IM-5 (S3, WCAG 2.2.2): the map's "Pause motion" choice is kept in the settings store, and a device set to reduce
// motion starts still. Each test loads the modules again, so each has a fresh page.
async function page(reduce: boolean) {
	vi.stubGlobal('matchMedia', (q: string) => ({ matches: reduce && q === '(prefers-reduced-motion: reduce)' }));
	vi.resetModules();
	return { ...(await import('./motion.svelte.ts')), ...(await import('./store.ts')) };
}

describe('motion setting', () => {
	afterEach(() => vi.unstubAllGlobals());

	it('motion: reduce motion starts still even when the stored choice is playing', async () => {
		const p = await page(true);
		expect(p.startsPaused(false)).toBe(true);
		p.loadPaused(false);
		expect(p.paused()).toBe(true);
		p.setPaused(false); // "Play motion" still works on the page
		expect(p.paused()).toBe(false);
	});

	it('motion: setPaused saves the choice and loadPaused restores it', async () => {
		let p = await page(false);
		expect(p.startsPaused()).toBe(false);
		p.setPaused(true);
		expect(p.paused()).toBe(true);
		await vi.waitFor(async () => expect((await p.store.settings.get())?.paused).toBe(true));

		p = await page(false);
		expect(p.paused()).toBe(false);
		p.loadPaused((await p.store.settings.get())?.paused);
		expect(p.paused()).toBe(true);
		p.setPaused(false);
		await vi.waitFor(async () => expect((await p.store.settings.get())?.paused).toBe(false));
	});

	it('moves when there is no browser storage, and pressing Pause still holds on the page', async () => {
		vi.stubGlobal('indexedDB', undefined);
		const p = await page(false);
		vi.stubGlobal('matchMedia', undefined);
		expect(p.startsPaused()).toBe(false);
		p.setPaused(true);
		expect(p.paused()).toBe(true);
		expect(p.storeMode()).toBe('memory');
	});
});
