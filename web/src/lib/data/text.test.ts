import { afterEach, describe, expect, it } from 'vitest';
import examples from '#shared/rules/text-examples.json';
import { dateWords, fill, lang, oneLine, setLang, t, type Lang, type Slots, type TextKey } from './text.svelte.ts';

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

// AF-16: a date field's value in words, and a time that stays on one line.
describe('dates and times as shown', () => {
	afterEach(() => setLang('en'));

	it('says a picked date in words, in each language', () => {
		expect(dateWords('2026-12-10')).toBe('Thu, Dec 10');
		expect(dateWords('2027-01-03')).toBe('Sun, Jan 3');
		expect(dateWords('2028-02-29')).toBe('Tue, Feb 29');
		expect(dateWords('1969-12-31')).toBe('Wed, Dec 31');
		setLang('fil');
		expect(dateWords('2026-12-10')).toBe('Huw, Dis 10');
		setLang('ceb');
		expect(dateWords('2027-01-03')).toBe('Dom, Ene 3');
	});

	it('says nothing for an empty or impossible date', () => {
		for (const bad of ['', '2026-02-30', '2026-13-01', '10/12/2026', '2026-1-5', '0050-01-01']) expect(dateWords(bad)).toBe('');
	});

	it('keeps a time and its AM or PM together', () => {
		expect(oneLine('Dec 8, 9:00 AM')).toBe('Dec 8, 9:00 AM');
		expect(oneLine('Dec 8, 5:00 PM to 11:30 PM')).toBe('Dec 8, 5:00 PM to 11:30 PM');
		expect(oneLine('Dec 8')).toBe('Dec 8');
	});
});
