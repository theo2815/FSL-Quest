import { describe, expect, it } from 'vitest';
import { examRow, needsYou, notedRow, pointsText, publicLesson, reachLine, resultLines, sections, workLine, workMark, type WorkResult } from './main.ts';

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
		expect(publicLesson('everyday', 3)).toBe('Everyday FSL · Lesson 3');
	});
});

// The rows of the exam review on SCR-58 (FR-102, FR-110): each result in words and an icon, never a percent.
describe('exam review rows', () => {
	it.each([
		[{ n: 1, kind: 'watch-pick', result: 'right' }, 'Item 1 · Watch & Pick', 'Right', 'right', false],
		[{ n: 2, kind: 'match', result: 'right' }, 'Item 2 · Match', 'Right', 'right', false],
		[{ n: 3, kind: 'watch-pick', result: 'miss', answer: { id: 'sign-b', word: 'B' } }, 'Item 3 · Watch & Pick', 'Not this one. The answer is B.', 'miss', false],
		[{ n: 4, kind: 'sign-check', sign: { id: 'sign-a', word: 'A' }, result: 'not-passed' }, 'Item 4 · Sign Check: A', 'Not passed', 'not-passed', true],
		[{ n: 5, kind: 'sign-check', sign: { id: 'sign-c', word: 'C' }, result: 'skipped' }, 'Item 5 · Sign Check: C', 'Skipped (camera)', 'skipped', true],
		[{ n: 6, to: 10, result: 'right' }, 'Items 6 to 10', 'Right', 'right', false]
	] as const)('%o reads "%s", "%s"', (item, title, words, status, flag) => {
		const row = examRow(item);
		expect(row.title).toBe(title);
		expect(row.mark).toMatchObject({ text: words, status });
		expect(row.mark.icon).toBeTruthy();
		expect(row.flag).toBe(flag);
	});

	it("examRow prints the sign's word for a Sign Check item", () => {
		expect(examRow({ n: 4, kind: 'sign-check', sign: { id: 'sign-a', word: 'Ey' }, result: 'right' }).title).toBe('Item 4 · Sign Check: Ey');
		expect(examRow({ n: 3, kind: 'watch-pick', result: 'miss', answer: { id: 'sign-b', word: 'Bi' } }).mark.text).toBe(
			'Not this one. The answer is Bi.'
		);
	});

	it('examRow flags only a missed or skipped Sign Check item', () => {
		const a = { id: 'sign-a', word: 'A' };
		expect(examRow({ n: 1, kind: 'sign-check', sign: a, result: 'not-passed' }).flag).toBe(true);
		expect(examRow({ n: 1, kind: 'sign-check', sign: a, result: 'skipped' }).flag).toBe(true);
		expect(examRow({ n: 1, kind: 'sign-check', sign: a, result: 'right' }).flag).toBe(false);
		expect(examRow({ n: 1, kind: 'watch-pick', result: 'miss', answer: a }).flag).toBe(false);
	});

	it('says a miss in the warm tone, never as a score', () => {
		expect(examRow({ n: 4, kind: 'sign-check', sign: { id: 'sign-a', word: 'A' }, result: 'not-passed' }).mark.tone).toBe('miss');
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
		[{ n: 4, sign: { id: 'sign-a', word: 'A' }, note: 'teacher-pass' }, 'Item 4 · Sign Check: A', 'Passed by teacher', 'You flagged it. Your teacher checked the sign in person.'],
		[{ n: 5, sign: { id: 'sign-c', word: 'C' }, note: 'redo' }, 'Item 5 · Sign Check: C', 'Redo allowed', undefined],
		[{ n: 6, sign: { id: 'sign-e', word: 'E' }, note: 'excused' }, 'Item 6 · Sign Check: E', 'Excused by teacher', 'It is left out of your result.'],
		[{ sign: { id: 'sign-k', word: 'K' }, note: 'flagged' }, 'Sign Check: K', 'Flag sent. Waiting for your teacher.', undefined]
	] as const)('%o reads "%s", "%s"', (item, title, words, why) => {
		const row = notedRow(item);
		expect(row.title).toBe(title);
		expect(row.mark).toMatchObject({ text: words, status: item.note });
		expect(row.mark.icon).toBeTruthy();
		expect(row.why).toBe(why);
	});
});

// NFR-49: an item names its sign by the sign's id; the word is only what the screen prints in the text language.
describe('my class results: the sign id', () => {
	it('noted item keeps the sign id, so a language change does not change what is stored', () => {
		const en = { n: 5, sign: { id: 'sign-c', word: 'C' }, note: 'redo' } as const;
		const fil = { n: 5, sign: { id: 'sign-c', word: 'Si' }, note: 'redo' } as const;
		expect(notedRow(en).title).toBe('Item 5 · Sign Check: C');
		expect(notedRow(fil).title).toBe('Item 5 · Sign Check: Si');
		const work = (item: typeof en | typeof fil): WorkResult[] => [{ kind: 'exam', title: 'A', attempts: 1, result: { n: 8, total: 10 }, items: [item] }];
		// What is handed on (and stored) is the item itself, its id untouched; only the printed title follows the language.
		expect(needsYou(work(fil))[0].item).toBe(fil);
		expect(fil.sign.id).toBe(en.sign.id);
	});
});

// AF-39 (audit L974, OS-23): the count says when a teacher's pass is in it (FR-112); an excused item stays left out
// (FR-100). A skipped item counts as not passed until the teacher acts (FR-99), so it needs no words here.
describe("my class results: the teacher's pass in the count", () => {
	const exam = { kind: 'exam', title: 'Sample', attempts: 1, result: { n: 8, total: 10 } } as const;
	it("says so only when a teacher's pass is counted", () => {
		expect(resultLines({ ...exam, items: [{ n: 4, sign: { id: 'sign-a', word: 'A' }, note: 'teacher-pass' }] }).count).toBe(
			"8 of 10 right, with your teacher's pass"
		);
		expect(resultLines({ ...exam, items: [{ n: 5, sign: { id: 'sign-c', word: 'C' }, note: 'redo' }] }).count).toBe('8 of 10 right');
		expect(resultLines({ ...exam, out: 1, items: [{ n: 4, sign: { id: 'sign-a', word: 'A' }, note: 'teacher-pass' }] }).count).toBe(
			"8 of 10 right, with your teacher's pass. Left out: 1"
		);
	});
});

// AF-39 (audit L968): the items the teacher allowed again come first, under "Needs you", each with its work's place.
describe('my class results: needs you', () => {
	it('lists only the numbered items with a redo allowed', () => {
		const redo = { n: 5, sign: { id: 'sign-c', word: 'C' }, note: 'redo' } as const;
		const results: WorkResult[] = [
			{ kind: 'exam', title: 'A', attempts: 1, result: { n: 8, total: 10 }, items: [{ n: 4, sign: { id: 'sign-a', word: 'A' }, note: 'teacher-pass' }, redo] },
			{ kind: 'lesson', title: 'B', items: [{ sign: { id: 'sign-k', word: 'K' }, note: 'flagged' }] },
			{ kind: 'exam', title: 'C', attempts: 1, result: { n: 9, total: 9 }, items: [{ n: 2, sign: { id: 'sign-b', word: 'B' }, note: 'redo' }] }
		];
		expect(needsYou(results)).toEqual([
			{ w: 0, work: 'A', item: redo },
			{ w: 2, work: 'C', item: { n: 2, sign: { id: 'sign-b', word: 'B' }, note: 'redo' } }
		]);
		expect(needsYou([results[1]])).toEqual([]);
	});
});

// AF-39 (audit L946): on the leaderboard only the student's own row says how far the next place is (FR-105); no row,
// the last one included, is ever marked for its place.
describe('leaderboard: points to the next place', () => {
	const board = [{ points: 180 }, { points: 150 }, { points: 120, you: true }, { points: 60 }];
	it("says it on the student's own row only", () => {
		expect(board.map((_, i) => reachLine(board, i))).toEqual([undefined, undefined, '30 points to reach number 2', undefined]);
	});
	it('says nothing at the top or on a tie', () => {
		expect(reachLine([{ points: 90, you: true }, { points: 60 }], 0)).toBeUndefined();
		expect(reachLine([{ points: 90 }, { points: 90, you: true }], 1)).toBeUndefined();
	});
	it('still helps the student in last place', () => {
		expect(reachLine([{ points: 90 }, { points: 60, you: true }], 1)).toBe('30 points to reach number 1');
	});
	// AF-45c: one point is said in the singular, on the gap and on a row's points.
	it('says one point, not "1 points"', () => {
		expect(reachLine([{ points: 61 }, { points: 60, you: true }], 1)).toBe('1 point to reach number 1');
		expect([1, 2, 0].map(pointsText)).toEqual(['1 point', '2 points', '0 points']);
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
