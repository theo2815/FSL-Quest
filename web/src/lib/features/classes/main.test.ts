import { describe, expect, it } from 'vitest';
import { examRow, notedRow, publicLesson, resultLines, sections, workLine, workMark } from './main.ts';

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

// My class results on SCR-61 (FR-100, FR-110, FR-111, FR-113): each piece of work's lines, and each noted item with
// the teacher's decision in words and an icon. A count of items, never a percent.
describe('my class results', () => {
	it.each([
		[{ kind: 'exam', attempts: 1, result: { n: 8, total: 10 } }, 'Exam · best of 1 attempt', '8 of 10 right'],
		[{ kind: 'exam', attempts: 2, result: { n: 9, total: 9 }, out: 1 }, 'Exam · best of 2 attempts', '9 of 9 right. Left out: 1'],
		[{ kind: 'lesson' }, 'Class lesson', undefined]
	] as const)('%o reads "%s", "%s"', (work, meta, count) => {
		const lines = resultLines({ title: 'Sample', items: [], ...work });
		expect(lines.meta).toBe(meta);
		expect(lines.count).toBe(count);
		expect(lines.count ?? '').not.toContain('%');
	});

	it('marks a finished class lesson Completed or Mastered (FR-113)', () => {
		expect(resultLines({ kind: 'lesson', title: 'Sample', items: [], done: 'mastered' }).mark).toEqual({
			icon: 'star',
			tone: 'right',
			status: 'mastered',
			text: 'Mastered'
		});
		expect(resultLines({ kind: 'lesson', title: 'Sample', items: [], done: 'completed' }).mark?.text).toBe('Completed');
	});

	it.each([
		[{ n: 4, sign: 'letter.a', note: 'teacher-pass' }, 'Item 4 · Sign Check: A', 'Passed by teacher', 'You flagged it. Your teacher checked the sign in person.', false],
		[{ n: 5, sign: 'letter.c', note: 'redo' }, 'Item 5 · Sign Check: C', 'Redo allowed', undefined, true],
		[{ n: 6, sign: 'letter.e', note: 'excused' }, 'Item 6 · Sign Check: E', 'Excused by teacher', 'It is left out of your result.', false],
		[{ sign: 'letter.k', note: 'flagged' }, 'Sign Check: K', 'Flag sent. Waiting for your teacher.', undefined, false]
	] as const)('%o reads "%s", "%s"', (item, title, words, why, redo) => {
		const row = notedRow(item);
		expect(row.title).toBe(title);
		expect(row.mark).toMatchObject({ text: words, status: item.note });
		expect(row.mark.icon).toBeTruthy();
		expect(row.why).toBe(why);
		expect(row.redo).toBe(redo);
	});
});

// The class's section links (FR-107): the leaderboard link only while the teacher leaves it on; the current one opens
// nothing.
describe('class sections', () => {
	const on = { onWork: () => {}, onLeaderboard: () => {}, onResults: () => {} };
	it('lists the leaderboard only while it is on', () => {
		expect(sections('work', true, on).map((l) => l.label)).toEqual(['Class work', 'Leaderboard', 'My results']);
		expect(sections('results', false, on).map((l) => l.label)).toEqual(['Class work', 'My results']);
	});
	it('marks the current section and gives it no callback', () => {
		const board = sections('board', true, on)[1];
		expect(board).toEqual({ label: 'Leaderboard', icon: 'trophy', current: true });
		expect(sections('board', true, on)[0].onselect).toBe(on.onWork);
	});
});
