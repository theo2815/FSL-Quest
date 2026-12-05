import { describe, expect, it } from 'vitest';
import { oneLine } from '#lib/data/text.svelte.ts';
import {
	cameraCount,
	courseName,
	examNotes,
	examRow,
	itemLine,
	itemMark,
	needsLook,
	pickRow,
	resultMarks,
	sections,
	selectAll,
	signCheckOff,
	typeName,
	whenWords,
	windowShort,
	workMark,
	workRow,
	type ExamType
} from './main.ts';

// A sign in the lesson builder's list, SCR-78 (FR-82): ticked or not; a sign locked on the teacher's own map can still
// be picked and says so; once 8 are picked, the others are off until one is unticked.
describe("the lesson builder's sign rows", () => {
	const hello = { id: 'sign-hello', word: 'Hello' };
	const book = { id: 'sign-book', word: 'Book' };
	it('a picked sign is chosen and never off, even when the list is full', () => {
		expect(pickRow(hello, ['sign-hello'], true)).toEqual({ label: 'Hello', chosen: true, off: false });
	});
	it('a sign not picked is off only when the list is full', () => {
		expect(pickRow(book, ['sign-hello'], false)).toMatchObject({ chosen: false, off: false });
		expect(pickRow(book, ['sign-hello'], true)).toMatchObject({ chosen: false, off: true });
	});
	it('pickRow marks a sign chosen by its id, not by its word', () => {
		const one = { id: 'sign-a1', word: 'A' };
		const two = { id: 'sign-a2', word: 'A' };
		expect(pickRow(one, ['sign-a2'], false).chosen).toBe(false);
		expect(pickRow(two, ['sign-a2'], false).chosen).toBe(true);
		expect(pickRow(one, ['A'], false).chosen).toBe(false);
	});
	it('pickRow shows the word of the text language', () => {
		expect(pickRow({ id: 'sign-hello', word: 'Kumusta' }, [], false).label).toBe('Kumusta');
	});
	it('a sign locked on your map says so with the lock icon, and can still be picked', () => {
		expect(pickRow({ id: 'sign-teacher', word: 'Teacher', locked: true }, [], false)).toEqual({
			label: 'Teacher',
			chosen: false,
			off: false,
			sub: { icon: 'lock', tone: 'locked', status: 'locked', text: 'Locked on your map. You can still pick it.' }
		});
	});
	it('an off sign never says "You can still pick it"', () => {
		expect(pickRow({ ...book, locked: true }, ['sign-hello'], true)).toEqual({ label: 'Book', chosen: false, off: true });
	});
	const course = [hello, { id: 'sign-morning', word: 'Good morning' }, { id: 'sign-bye', word: 'Goodbye' }];
	const seven = ['sign-afternoon', 'sign-sorry', 'sign-please', 'sign-teacher', 'sign-book', 'sign-thanks', 'sign-a'];
	it('"Select all" picks the signs of the course not yet picked, in list order, only as many as fit in 8', () => {
		expect(selectAll(course, ['sign-morning'])).toEqual(['sign-hello', 'sign-bye']);
		expect(selectAll(course, seven)).toEqual(['sign-hello']);
		expect(selectAll(course, ['sign-hello', 'sign-morning', 'sign-bye'])).toEqual([]);
	});
	it('selectAll returns ids not yet picked, in list order, only as many as still fit in 8', () => {
		expect(selectAll(course, ['Hello'])).toEqual(['sign-hello', 'sign-morning', 'sign-bye']);
		expect(selectAll(course, seven.slice(0, 6))).toEqual(['sign-hello', 'sign-morning']);
		expect(selectAll(course, [...seven, 'sign-z'])).toEqual([]);
	});
	it('names a course', () => {
		expect(courseName('school')).toBe('FSL for School');
	});
});

// A piece of class work on the teacher's class page, SCR-73 (FR-81, FR-85, FR-86, FR-89, FR-108).
describe("the teacher's class work", () => {
	const greetings = { kind: 'lesson', title: 'Greetings', status: 'published', date: 'Dec 5', done: { n: 3, total: 5 } } as const;
	const colors = { kind: 'lesson', title: 'Colors', status: 'draft' } as const;
	const assigned = { kind: 'assigned', course: 'everyday', lesson: 3, status: 'assigned', date: 'Dec 6', done: { n: 1, total: 5 } } as const;
	const exam = { kind: 'exam', title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM' } as const;

	it.each([
		[greetings, 'eye', 'Published'],
		[colors, 'pencil', "Draft. Students can't see it yet."],
		[assigned, 'eye', 'Assigned'],
		[exam, 'lock', 'Not open yet']
	] as const)('%o says its state with the icon %s and in words', (work, icon, text) => {
		expect(workMark(work)).toMatchObject({ icon, status: work.status, text });
	});

	it('is a table row: title, type, date, state, and students done as words and a bar, never a percent', () => {
		const open = () => {};
		const row = workRow(greetings, open);
		expect(row.head).toBe('Greetings');
		expect(row.cells.slice(0, 2)).toEqual(['Class lesson', 'Due Dec 5']);
		expect(row.cells.slice(3)).toEqual([
			{ progress: { value: 3, max: 5, text: '3 of 5 students done' } },
			{ action: { label: 'Open', icon: 'arrow-right', onclick: open } }
		]);
		expect(JSON.stringify(row)).not.toMatch(/%/);
	});

	it.each([
		[colors, 'Colors', 'Class lesson', 'No due date'],
		[assigned, 'Everyday FSL · Lesson 3', 'Assigned lesson', 'Due Dec 6'],
		[exam, 'Alphabet Check 1', 'Exam', 'Opens Dec 8, 9:00 AM']
	] as const)('%o is the row "%s", %s, %s', (work, head, type, date) => {
		const row = workRow(work);
		expect(row.head).toBe(head);
		expect(row.cells.slice(0, 2)).toEqual([type, date]);
	});

	it('work nobody can do yet has no count, only Open', () => {
		expect(workRow({ ...greetings, done: { n: 0, total: 0 } }).cells[3]).toBe('');
		expect(workRow(colors).cells.slice(3)).toEqual(['', { action: { label: 'Open', icon: 'arrow-right' } }]);
		expect(workRow(exam).cells.slice(3)).toEqual(['', { action: { label: 'Open', icon: 'arrow-right' } }]);
	});

	it('marks work that is due soon, and work that is overdue in the warm colour, beside its state', () => {
		expect(workRow(greetings).cells[2]).toEqual({ marks: [workMark(greetings)] });
		expect(workRow({ ...assigned, due: 'soon' }).cells[2]).toEqual({
			marks: [workMark(assigned), { icon: 'timer', tone: 'plain', status: 'due-soon', text: 'Due soon' }]
		});
		expect(workRow({ ...colors, due: 'overdue' }).cells[2], 'never on a draft').toEqual({ marks: [workMark(colors)] });
		expect(workRow({ ...greetings, date: undefined, due: 'soon' }).cells[2], 'never without a date').toEqual({ marks: [workMark(greetings)] });
		expect(workRow({ ...greetings, due: 'overdue' }).cells[2]).toEqual({
			marks: [workMark(greetings), { icon: 'timer', tone: 'miss', status: 'overdue', text: 'Overdue' }]
		});
	});
});

// A sign in the exam builder's list, SCR-82 (FR-47, FR-91): ticked or not; a sign that is not on the camera list says
// so in words, and Sign Check is off only when no picked sign is on it, never hidden without its reason.
describe("the exam builder's signs and Sign Check", () => {
	const signs = [
		{ id: 'sign-a', word: 'A', camera: true },
		{ id: 'sign-j', word: 'J', camera: false },
		{ id: 'sign-z', word: 'Z', camera: false }
	];
	it('a sign on the camera list is a plain row', () => {
		expect(examRow(signs[0], ['sign-a'])).toEqual({ label: 'A', chosen: true });
	});
	it('examRow marks a sign that is not on the camera list', () => {
		expect(examRow(signs[1], ['sign-j'])).toMatchObject({ label: 'J', chosen: true, sub: { icon: 'camera-off', status: 'no-camera' } });
		expect(examRow(signs[1], ['J'])).toMatchObject({ chosen: false });
	});
	it('a sign not on the camera list says so with the camera-off icon', () => {
		expect(examRow(signs[1], [])).toEqual({
			label: 'J',
			chosen: false,
			sub: { icon: 'camera-off', tone: 'plain', status: 'no-camera', text: 'Not on the camera list. Watch & Pick and Match only.' }
		});
	});
	it('Sign Check is off only when signs are picked and none of them is on the camera list', () => {
		expect(signCheckOff(signs, ['sign-j', 'sign-z'])).toBe(true);
		expect(signCheckOff(signs, ['sign-a', 'sign-j'])).toBe(false);
		expect(signCheckOff(signs, [])).toBe(false);
	});
	it('signCheckOff is true when signs are picked and none is on the camera list', () => {
		expect(signCheckOff(signs, ['sign-j'])).toBe(true);
		expect(signCheckOff(signs, ['A', 'sign-j'])).toBe(true);
	});
	it('names the question types', () => {
		expect(['watch-pick', 'match', 'sign-check'].map((type) => typeName(type as ExamType))).toEqual(['Watch & Pick', 'Match', 'Sign Check']);
	});
	// AF-42 item 1 (audit L1074): the tray counts the camera items the exam will have, from the picks.
	it('counts the camera items: picked signs on the camera list, only while Sign Check is ticked', () => {
		const all: ExamType[] = ['watch-pick', 'match', 'sign-check'];
		expect(cameraCount(signs, ['sign-a', 'sign-j'], all)).toBe('Camera items: 1, without camera: 1');
		expect(cameraCount(signs, ['sign-a', 'sign-j'], ['watch-pick'])).toBe('Camera items: 0, without camera: 2');
		expect(cameraCount(signs, ['sign-j', 'sign-z'], all)).toBe('Camera items: 0, without camera: 2');
		// A sign listed under two courses is still one pick.
		expect(cameraCount([...signs, signs[0]], ['sign-a', 'sign-j'], all)).toBe('Camera items: 1, without camera: 1');
	});
	it('cameraCount counts the picked signs on the camera list when Sign Check is ticked', () => {
		const all: ExamType[] = ['watch-pick', 'match', 'sign-check'];
		expect(cameraCount(signs, ['sign-a'], all)).toBe('Camera items: 1, without camera: 0');
		expect(cameraCount(signs, ['A', 'sign-j'], all)).toBe('Camera items: 0, without camera: 2');
	});
});

// AF-42 item 2 (audit L1079): the recap before Publish, SCR-83, in Philippine time as the fields hold it (FR-93).
describe("the exam's publish recap", () => {
	it('says a date and time in words, the time on one line', () => {
		expect(whenWords({ date: '2026-12-10', time: '09:00' })).toBe(oneLine('Thu, Dec 10, 9:00 AM'));
		expect(whenWords({ date: '2026-12-10', time: '17:05' })).toBe(oneLine('Thu, Dec 10, 5:05 PM'));
		expect(whenWords({ date: '2026-12-10', time: '00:30' })).toBe(oneLine('Thu, Dec 10, 12:30 AM'));
		expect(whenWords({ date: '2026-12-10', time: '12:00' })).toBe(oneLine('Thu, Dec 10, 12:00 PM'));
		expect(whenWords({ date: '', time: '09:00' })).toBe('');
		expect(whenWords({ date: '2026-12-10', time: '' })).toBe('');
	});
	it('warns only when the open window is shorter than the time limit', () => {
		const day = { opens: { date: '2026-12-10', time: '09:00' }, closes: { date: '2026-12-10', time: '17:00' } };
		expect(windowShort({ ...day, limit: '20' })).toBe(false);
		expect(windowShort({ ...day, limit: '480' })).toBe(false);
		expect(windowShort({ ...day, limit: '481' })).toBe(true);
		expect(windowShort({ limit: '20', opens: day.opens, closes: { date: '2026-12-10', time: '09:15' } })).toBe(true);
		expect(windowShort({ limit: '20', opens: { date: '2026-12-09', time: '23:50' }, closes: { date: '2026-12-10', time: '00:10' } })).toBe(false);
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
		expect(links.map((l) => l.label)).toEqual(['Work', 'Students', 'Results', 'Class settings']);
		expect(links.map((l) => !!l.current)).toEqual([false, true, false, false]);
		expect(links[1].onselect).toBeUndefined();
		expect(links[0].onselect).toBe(go);
	});
});

// The class's results, SCR-87 to SCR-89 (FR-100, FR-104, FR-108, FR-110, FR-111, NFR-26, NFR-42, NFR-43): each
// state is an icon and words, a result is items right, never a percent.
describe("the teacher's results", () => {
	it('marks Results as current on the results pages', () => {
		const go = () => {};
		const links = sections('results', { onWork: go, onStudents: go, onClassSettings: go });
		expect(links.map((l) => !!l.current)).toEqual([false, false, true, false]);
		expect(links[2].onselect).toBeUndefined();
	});

	it.each([
		['not-started', 'circle', 'Not started'],
		['in-progress', 'circle-dot', 'In progress'],
		['completed', 'circle-check', 'Completed'],
		['mastered', 'star', 'Mastered']
	] as const)('a lesson %s says so with the icon %s', (status, icon, text) => {
		expect(resultMarks({ status })).toEqual([expect.objectContaining({ icon, status, text })]);
	});
	it("an exam shows the best attempt as items right, and marks the skipped camera items", () => {
		expect(resultMarks({ status: 'best', right: 8, total: 10, skipped: 1 })).toEqual([
			{ icon: 'trophy', tone: 'plain', status: 'best', text: '8 of 10 right' },
			{ icon: 'camera-off', tone: 'plain', status: 'skipped', text: '1 Skipped (camera)' }
		]);
		const [best, ...rest] = resultMarks({ status: 'best', right: 9, total: 10 });
		expect(best.text).not.toMatch(/%/);
		expect(rest).toEqual([]);
	});

	// SCR-87 (AF-43, audit L1125): the students to follow up come first; the others fold away.
	it('a student needs a look when some work is not started or a camera item was skipped', () => {
		expect(needsLook([{ status: 'completed' }, { status: 'not-started' }])).toBe(true);
		expect(needsLook([{ status: 'mastered' }, { status: 'best', right: 7, total: 10, skipped: 1 }])).toBe(true);
		expect(needsLook([{ status: 'in-progress' }, { status: 'best', right: 9, total: 10, skipped: 0 }, { status: 'best', right: 9, total: 10 }])).toBe(false);
		expect(needsLook([])).toBe(false);
	});

	it('an attempt with nothing to check says so', () => {
		expect(examNotes({ skipped: 0, late: false, extra: 0 })).toEqual([
			{ icon: 'circle-check', tone: 'plain', status: 'none', text: 'Nothing to check' }
		]);
	});
	it('notes a skipped camera item, a late attempt and an extra attempt in words, never by colour alone', () => {
		expect(examNotes({ skipped: 2, late: true, extra: 1 })).toEqual([
			{ icon: 'camera-off', tone: 'plain', status: 'skipped', text: '2 Skipped (camera)' },
			{ icon: 'timer', tone: 'plain', status: 'late', text: 'Received late' },
			{ icon: 'info', tone: 'plain', status: 'extra', text: '1 extra attempt, not counted' }
		]);
	});

	it.each([
		['flagged', 'flag', 'Student says the camera was wrong'],
		['not-passed', 'circle-dashed', 'Not passed'],
		['skipped', 'camera-off', 'Skipped (camera)']
	] as const)('a camera item %s says so with the icon %s', (status, icon, text) => {
		expect(itemMark(status)).toMatchObject({ icon, status, text });
	});

	it("names an exam's camera item by its number, a lesson's by its work", () => {
		expect(itemLine({ work: { kind: 'exam', title: 'Alphabet Check 1' }, n: 4, sign: { id: 'sign-a', word: 'A' } })).toBe(
			'Alphabet Check 1 · item 4 · Sign Check: A'
		);
		expect(itemLine({ work: { kind: 'lesson', title: 'Colors' }, sign: { id: 'sign-red', word: 'Red' } })).toBe('Colors · Sign Check: Red');
		expect(itemLine({ work: { kind: 'assigned', course: 'everyday', lesson: 3 }, sign: { id: 'sign-thanks', word: 'Thank you' } })).toBe(
			'Everyday FSL · Lesson 3 · Sign Check: Thank you'
		);
	});
});
