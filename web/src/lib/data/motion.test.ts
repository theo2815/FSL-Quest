import { afterEach, describe, expect, it, vi } from 'vitest';
import { paused, setPaused, startsPaused } from './motion.svelte.ts';

// IM-5 (S3, WCAG 2.2.2): the map's "Pause motion" choice is remembered on this device, and a device set to reduce
// motion starts still.
function device(reduce: boolean, saved: Record<string, string> = {}) {
	vi.stubGlobal('matchMedia', (q: string) => ({ matches: reduce && q === '(prefers-reduced-motion: reduce)' }));
	vi.stubGlobal('localStorage', {
		getItem: (k: string) => saved[k] ?? null,
		setItem: (k: string, v: string) => void (saved[k] = v)
	});
	return saved;
}

describe('motion setting', () => {
	afterEach(() => vi.unstubAllGlobals());

	it('starts still on a device set to reduce motion, even after "Play motion" was pressed', () => {
		device(true);
		expect(startsPaused()).toBe(true);
		const saved = device(true);
		setPaused(false);
		expect(startsPaused()).toBe(true);
		expect(Object.keys(saved)).toHaveLength(1);
	});

	it('moves by default, and remembers the last choice on this device', () => {
		const saved = device(false);
		expect(startsPaused()).toBe(false);
		setPaused(true);
		expect(paused()).toBe(true);
		expect(startsPaused()).toBe(true);
		setPaused(false);
		expect(paused()).toBe(false);
		expect(startsPaused()).toBe(false);
		expect(Object.keys(saved)).toHaveLength(1);
	});

	it('moves when there is no browser storage, and pressing Pause still holds on the page', () => {
		vi.stubGlobal('matchMedia', undefined);
		vi.stubGlobal('localStorage', undefined);
		expect(startsPaused()).toBe(false);
		setPaused(true);
		expect(paused()).toBe(true);
	});
});
