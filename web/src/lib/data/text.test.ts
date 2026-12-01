import { afterEach, describe, expect, it } from 'vitest';
import examples from '#shared/rules/text-examples.json';
import { fill, lang, setLang, t, type Lang, type Slots, type TextKey } from './text.svelte.ts';

// The same examples the Android loader must pass (shared/rules/text-examples.json).
describe('text loader', () => {
	afterEach(() => setLang('en'));

	it.each(examples.lookup)('gives the $lang line of $key', (x) => {
		setLang(x.lang as Lang);
		expect(t(x.key as TextKey)).toBe(x.expect);
	});

	it.each(examples.fill)('fills "$line"', (x) => {
		expect(fill(x.line, x.slots as Slots)).toBe(x.expect);
	});

	it('starts in English and keeps the language it is given', () => {
		expect(lang()).toBe('en');
		setLang('ceb');
		expect(lang()).toBe('ceb');
	});
});
