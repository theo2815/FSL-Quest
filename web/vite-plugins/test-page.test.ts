import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Plugin } from 'vite';
import { testPagePlugin } from './test-page.ts';

afterEach(() => {
	vi.unstubAllEnvs();
});

const PAGE = '/repo/web/src/lib/features/signchecktest/';

/** What the plugin answers for a file in a build of `kind`: '' (left out) or undefined (let in). */
function load(kind: string | undefined, id: string, mode = 'production') {
	vi.stubEnv('FSLQ_BUILD', kind);
	const plugin: Plugin = testPagePlugin();
	const config = typeof plugin.config === 'function' ? plugin.config : plugin.config?.handler;
	const hook = typeof plugin.load === 'function' ? plugin.load : plugin.load?.handler;
	void config?.call({} as never, {}, { command: 'build', mode });
	return hook?.call({} as never, id);
}

describe('test-page vite plugin', () => {
	it('FR-21: a normal build gets an empty file for every file of the test page', () => {
		for (const file of ['counts.ts', 'words.json', 'words.ts', 'signchecktest.holder.svelte.ts', 'SignCheckTestScreen.svelte', 'counts.ts?raw']) {
			expect(load('normal', PAGE + file), file).toBe('');
		}
		expect(load('normal', 'C:\\repo\\web\\src\\lib\\features\\SignCheckTest\\counts.ts')).toBe('');
	});

	it('FR-21: a dev build, a study build and the gallery keep the test page', () => {
		for (const kind of ['dev', 'study', undefined]) expect(load(kind, `${PAGE}counts.ts`)).toBeUndefined();
		expect(load('normal', `${PAGE}counts.ts`, 'gallery')).toBeUndefined();
	});

	it('FR-21: a normal build keeps every other file', () => {
		for (const file of ['session/SigningScreen.svelte', 'signchecktest-notes/x.ts', 'accuracytest/tally.ts']) {
			expect(load('normal', `/repo/web/src/lib/features/${file}`), file).toBeUndefined();
		}
	});
});
