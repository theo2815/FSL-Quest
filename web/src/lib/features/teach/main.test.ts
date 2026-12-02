import { describe, expect, it } from 'vitest';
import { sections, workLine, workMark } from './main.ts';

// A piece of class work on the teacher's class page, SCR-73 (FR-81, FR-85, FR-86, FR-89, FR-108).
describe("the teacher's class work", () => {
	it.each([
		[{ kind: 'lesson', title: 'Greetings', status: 'published', date: 'Dec 5', done: { n: 3, total: 5 } }, 'Class lesson · due Dec 5'],
		[{ kind: 'lesson', title: 'Colors', status: 'draft' }, 'Class lesson · no due date'],
		[{ kind: 'assigned', course: 'everyday', lesson: 3, status: 'assigned', date: 'Dec 6', done: { n: 1, total: 5 } }, 'Assigned lesson · due Dec 6'],
		[{ kind: 'exam', title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM' }, 'Exam · opens Dec 8, 9:00 AM']
	] as const)('%o reads "%s"', (work, line) => {
		expect(workLine(work)).toBe(line);
	});

	it.each([
		[{ kind: 'lesson', title: 'Greetings', status: 'published', date: 'Dec 5', done: { n: 3, total: 5 } }, 'eye', 'Published. 3 of 5 students done.'],
		[{ kind: 'lesson', title: 'Colors', status: 'draft' }, 'pencil', "Draft. Students can't see it yet."],
		[{ kind: 'assigned', course: 'everyday', lesson: 3, status: 'assigned', date: 'Dec 6', done: { n: 1, total: 5 } }, 'eye', 'Assigned. 1 of 5 students done.'],
		[{ kind: 'exam', title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM' }, 'lock', 'Not open yet']
	] as const)('%o says its state with the icon %s and in words, counted in students, never a percent', (work, icon, text) => {
		expect(workMark(work)).toMatchObject({ icon, status: work.status, text });
		expect(text).not.toMatch(/%/);
	});
});

// The class's section links: Work, Students, Results, Settings. The current one has no callback.
describe("the teacher's class sections", () => {
	it('marks the current section and links the others', () => {
		const go = () => {};
		const links = sections('students', { onWork: go, onStudents: go, onResults: go, onClassSettings: go });
		expect(links.map((l) => l.label)).toEqual(['Work', 'Students', 'Results', 'Settings']);
		expect(links.map((l) => !!l.current)).toEqual([false, true, false, false]);
		expect(links[1].onselect).toBeUndefined();
		expect(links[0].onselect).toBe(go);
	});
});
