import { describe, expect, it } from 'vitest';
import { numbers } from '#lib/data/rules.ts';
import { countdown, handInLine, headerTitle, lessonHeader, lessonParts, skipWords, withBao } from './main.ts';

// The exam header of the session screens (SCR-56, SCR-62): the countdown (FR-98), no character while the exam runs,
// and what a skip records (FR-99).
describe('the exam header', () => {
	it.each([
		[760, '12:40 left', 'time-left'],
		[665, '11:05 left', 'time-left'],
		[61, '1:01 left', 'time-left'],
		[60, 'Last minute: 1:00', 'last-minute'],
		[58, 'Last minute: 0:58', 'last-minute'],
		[0, 'Last minute: 0:00', 'last-minute'],
		[5400, '90:00 left', 'time-left']
	] as const)('%i seconds left reads "%s", %s', (left, words, status) => {
		expect(countdown(left)).toEqual({ status, text: words });
	});

	it('countdown: the last minute starts at limits.lastMinuteSeconds of numbers.json', () => {
		expect(countdown(numbers.limits.lastMinuteSeconds).status).toBe('last-minute');
		expect(countdown(numbers.limits.lastMinuteSeconds + 1).status).toBe('time-left');
	});

	it.each([
		[0, 10, 'Every item has an answer.'],
		[1, 10, 'Not answered: 1 of 10 items.'],
		[10, 10, 'Not answered: 10 of 10 items.']
	] as const)('the hand-in confirm with %i of %i not answered says "%s" (OS-21)', (n, total, words) => {
		expect(handInLine(n, total)).toBe(words);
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

// The lesson parts (FR-26): a lesson with no camera step (the camera list is empty, FR-48) has no Sign Check part.
it('lessonParts: a lesson with a camera step has three parts', () => {
	expect(lessonParts({ title: 's10.l1' })).toEqual(['learn', 'quiz', 'check']);
});

it('lessonParts: a lesson with no camera step has two parts', () => {
	expect(lessonParts({ title: 's10.l1', noCamera: true })).toEqual(['learn', 'quiz']);
});

// The lesson's header from the holder (S2-10): the part, and a guest's results stay on this phone (FR-126).
it('lessonHeader: part 0 for learn and 1 for quiz, and backup is on-phone', () => {
	expect(lessonHeader({ name: 'Lesson 1 · A to E', part: 0, noCamera: false, offline: false })).toEqual({
		title: { typed: 'Lesson 1 · A to E' },
		part: 0,
		noCamera: undefined,
		offline: false,
		backup: 'on-phone'
	});
	expect(lessonHeader({ name: 'L', part: 1, noCamera: false, offline: false }).part).toBe(1);
});

it('lessonHeader: noCamera and offline pass through', () => {
	const h = lessonHeader({ name: 'L', part: 1, noCamera: true, offline: true });
	expect(h.noCamera).toBe(true);
	expect(h.offline).toBe(true);
	expect(lessonParts(h)).toEqual(['learn', 'quiz']);
});
