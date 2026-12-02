import { describe, expect, it } from 'vitest';
import { countdown, headerTitle, skipWords, withBao } from './main.ts';

// The exam header of the session screens (SCR-56, SCR-62): the countdown (FR-98), no character while the exam runs,
// and what a skip records (FR-99).
describe('the exam header', () => {
	it.each([
		[760, '12:40 left', 'time-left'],
		[665, '11:05 left', 'time-left'],
		[61, '1:01 left', 'time-left'],
		[60, '1:00 left', 'last-minute'],
		[58, '0:58 left', 'last-minute'],
		[0, '0:00 left', 'last-minute'],
		[5400, '90:00 left', 'time-left']
	] as const)('%i seconds left reads "%s", %s', (left, words, status) => {
		expect(countdown(left)).toEqual({ status, text: words });
	});

	it('shows the character in a lesson, a Challenge, a Final Quest and practice, never in an exam or a redo', () => {
		for (const run of [undefined, 'challenge', 'final', 'practice'] as const) expect(withBao({ title: 's10.l1', run })).toBe(true);
		for (const run of ['exam', 'redo'] as const) expect(withBao({ title: 's10.l1', run })).toBe(false);
	});

	it('says before the skip what it records', () => {
		expect(skipWords({ title: 's10.l1', run: 'exam' })).toEqual({ sub: 'Saved as Skipped (camera)' });
		expect(skipWords({ title: 's10.l1', run: 'redo' })).toEqual({ sub: 'It stays Skipped (camera)' });
		expect(skipWords({ title: 's10.l1' })).toEqual({});
	});

	it("shows the teacher's title as typed, and the app's own titles in the text language", () => {
		expect(headerTitle({ title: { typed: 'Alphabet Check 1' }, run: 'exam' })).toBe('Alphabet Check 1');
		expect(headerTitle({ title: 's10.l1' })).toBe('Lesson 1 · A to E');
	});
});
