import { describe, expect, it } from 'vitest';
import { courseName, examRow, pickRow, sections, signCheckOff, typeName, workLine, workMark, type ExamType } from './main.ts';

// A sign in the lesson builder's list, SCR-78 (FR-82): ticked or not; a sign locked on the teacher's own map can still
// be picked and says so; once 8 are picked, the others are off until one is unticked.
describe("the lesson builder's sign rows", () => {
	it('a picked sign is chosen and never off, even when the list is full', () => {
		expect(pickRow({ word: 'sg.hello' }, ['sg.hello'], true)).toEqual({ label: 'Hello', chosen: true, off: false });
	});
	it('a sign not picked is off only when the list is full', () => {
		expect(pickRow({ word: 'sg.book' }, ['sg.hello'], false)).toMatchObject({ chosen: false, off: false });
		expect(pickRow({ word: 'sg.book' }, ['sg.hello'], true)).toMatchObject({ chosen: false, off: true });
	});
	it('a sign locked on your map says so with the lock icon, and can still be picked', () => {
		expect(pickRow({ word: 'sg.teacher', locked: true }, [], false)).toEqual({
			label: 'Teacher',
			chosen: false,
			off: false,
			sub: { icon: 'lock', tone: 'locked', status: 'locked', text: 'Locked on your map. You can still pick it.' }
		});
	});
	it('an off sign never says "You can still pick it"', () => {
		expect(pickRow({ word: 'sg.book', locked: true }, ['sg.hello'], true)).toEqual({ label: 'Book', chosen: false, off: true });
	});
	it('names a course', () => {
		expect(courseName('school')).toBe('FSL for School');
	});
});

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

// A sign in the exam builder's list, SCR-82 (FR-47, FR-91): ticked or not; a sign that is not on the camera list says
// so in words, and Sign Check is off only when no picked sign is on it, never hidden without its reason.
describe("the exam builder's signs and Sign Check", () => {
	const signs = [
		{ word: 'tr.a', camera: true },
		{ word: 'tr.j', camera: false },
		{ word: 'tr.z', camera: false }
	] as const;
	it('a sign on the camera list is a plain row', () => {
		expect(examRow(signs[0], ['tr.a'])).toEqual({ label: 'A', chosen: true });
	});
	it('a sign not on the camera list says so with the camera-off icon', () => {
		expect(examRow(signs[1], [])).toEqual({
			label: 'J',
			chosen: false,
			sub: { icon: 'camera-off', tone: 'plain', status: 'no-camera', text: 'Not on the camera list. Watch & Pick and Match only.' }
		});
	});
	it('Sign Check is off only when signs are picked and none of them is on the camera list', () => {
		expect(signCheckOff(signs, ['tr.j', 'tr.z'])).toBe(true);
		expect(signCheckOff(signs, ['tr.a', 'tr.j'])).toBe(false);
		expect(signCheckOff(signs, [])).toBe(false);
	});
	it('names the question types', () => {
		expect(['watch-pick', 'match', 'sign-check'].map((type) => typeName(type as ExamType))).toEqual(['Watch & Pick', 'Match', 'Sign Check']);
	});
});

// The class's section links: Work, Students, Results, Settings. The current one has no callback.
describe("the teacher's class sections", () => {
	it('marks Settings as current on the class settings', () => {
		const go = () => {};
		const links = sections('settings', { onWork: go, onStudents: go, onResults: go });
		expect(links.map((l) => !!l.current)).toEqual([false, false, false, true]);
		expect(links[3].onselect).toBeUndefined();
	});
	it('marks the current section and links the others', () => {
		const go = () => {};
		const links = sections('students', { onWork: go, onStudents: go, onResults: go, onClassSettings: go });
		expect(links.map((l) => l.label)).toEqual(['Work', 'Students', 'Results', 'Settings']);
		expect(links.map((l) => !!l.current)).toEqual([false, true, false, false]);
		expect(links[1].onselect).toBeUndefined();
		expect(links[0].onselect).toBe(go);
	});
});
