import { expect, it, vi } from 'vitest';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { createHomeHolder } from '#lib/features/home/home.holder.svelte.ts';
import { createQuestMapHolder } from '#lib/features/home/questmap.holder.svelte.ts';
import { createPracticeHolder } from '#lib/features/practice/practice.holder.svelte.ts';
import { createProgressHolder } from '#lib/features/progress/progress.holder.svelte.ts';
import { createSettingsHolder } from '#lib/features/settings/settings.holder.svelte.ts';

// The main tabs (S2-25, F-010): every holder with the tab bar opens the other tabs through Nav.tab. Here and not in a
// feature's own test, because a feature never imports another feature.
it('practice and progress: every tab event calls Nav.tab', () => {
	const tab = vi.fn<(to: string) => void>();
	const nav = { home: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn(), course: vi.fn(), certificate: vi.fn(), privacy: vi.fn(), practiceRun: vi.fn(), signCheck: vi.fn(), tab };
	const d = { content: loadContent('dev'), numbers, store: createStore(), online: () => true, nav };
	const tabs = (e: Partial<Record<'onHome' | 'onPractice' | 'onProgress' | 'onSettings', () => void>>) => {
		tab.mockClear();
		for (const k of ['onHome', 'onPractice', 'onProgress', 'onSettings'] as const) e[k]?.();
		return tab.mock.calls.map(([to]) => to);
	};
	expect(tabs(createHomeHolder(d).events)).toEqual(['practice', 'progress', 'settings']);
	expect(tabs(createQuestMapHolder(d, 'alphabet').events)).toEqual(['practice', 'progress', 'settings']);
	expect(tabs(createPracticeHolder(d).events)).toEqual(['home', 'progress', 'settings']);
	expect(tabs(createProgressHolder(d).events)).toEqual(['home', 'practice', 'settings']);
	expect(tabs(createSettingsHolder(d).events)).toEqual(['home', 'practice', 'progress']);
});
