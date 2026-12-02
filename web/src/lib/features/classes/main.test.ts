import { describe, expect, it } from 'vitest';
import { publicLesson, workLine, workMark } from './main.ts';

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
