import { afterEach, describe, expect, it, vi } from 'vitest';

describe('online', () => {
	afterEach(() => vi.unstubAllGlobals());

	it("online: online() follows the browser's online and offline events", async () => {
		const win = new EventTarget();
		vi.stubGlobal('navigator', { onLine: false });
		vi.stubGlobal('addEventListener', win.addEventListener.bind(win));
		vi.resetModules();
		const { online } = await import('./online.svelte.ts');
		expect(online()).toBe(false);
		win.dispatchEvent(new Event('online'));
		expect(online()).toBe(true);
		win.dispatchEvent(new Event('offline'));
		expect(online()).toBe(false);
	});
});
