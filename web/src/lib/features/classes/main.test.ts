import { describe, expect, it } from 'vitest';
import { examRow, publicLesson, workLine, workMark } from './main.ts';

// The line under a piece of class work on SCR-53 and SCR-54 (FR-81, FR-85, FR-89).
describe('class work lines', () => {
	it.each([
		['lesson', 'not-started', 'Class lesson · due Dec 5'],
		['lesson', 'late', 'Class lesson · was due Dec 5'],
		['lesson', 'completed', 'Class lesson · done Dec 5'],
		['assigned', 'not-started', 'Assigned lesson · due Dec 5'],
		['exam', 'not-open', 'Exam · opens Dec 5']
	] as const)('a %s that is %s', (kind, status, line) => {
		expect(workLine(kind, status, 'Dec 5')).toBe(line);
	});

	it('says a passed due date in a warm tone, with an icon and words', () => {
		expect(workMark('late')).toEqual({
			icon: 'triangle-exclamation-point',
			tone: 'miss',
			status: 'late',
			text: 'Due date passed. You can still do it.'
		});
	});

	it('names an assigned public lesson by its course and number', () => {
		expect(publicLesson('everyday', 3)).toBe('Everyday FSL · Lesson 3');
	});
});

// The rows of the exam review on SCR-58 (FR-102, FR-110): each result in words and an icon, never a percent.
describe('exam review rows', () => {
	it.each([
		[{ n: 1, kind: 'watch-pick', result: 'right' }, 'Item 1 · Watch & Pick', 'Right', 'right', false],
		[{ n: 2, kind: 'match', result: 'right' }, 'Item 2 · Match', 'Right', 'right', false],
		[{ n: 3, kind: 'watch-pick', result: 'miss', answer: 'letter.b' }, 'Item 3 · Watch & Pick', 'Not this one. The answer is B.', 'miss', false],
		[{ n: 4, kind: 'sign-check', sign: 'letter.a', result: 'not-passed' }, 'Item 4 · Sign Check: A', 'Not passed', 'not-passed', true],
		[{ n: 5, kind: 'sign-check', sign: 'letter.c', result: 'skipped' }, 'Item 5 · Sign Check: C', 'Skipped (camera)', 'skipped', true],
		[{ n: 6, to: 10, result: 'right' }, 'Items 6 to 10', 'Right', 'right', false]
	] as const)('%o reads "%s", "%s"', (item, title, words, status, flag) => {
		const row = examRow(item);
		expect(row.title).toBe(title);
		expect(row.mark).toMatchObject({ text: words, status });
		expect(row.mark.icon).toBeTruthy();
		expect(row.flag).toBe(flag);
	});

	it('says a miss in the warm tone, never as a score', () => {
		expect(examRow({ n: 4, kind: 'sign-check', sign: 'letter.a', result: 'not-passed' }).mark.tone).toBe('miss');
	});
});
