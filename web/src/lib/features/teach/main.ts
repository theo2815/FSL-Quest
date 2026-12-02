// What the teacher's class screens share: a piece of class work's line and state, an assigned public lesson's name,
// a course's name, a sign row of the lesson builder, the class's section links and the main tabs.
import { t, type TextKey } from '#lib/data/text.svelte.ts';
import type { Mark } from '#lib/ui/mark.ts';
import type { Tab } from '#lib/ui/NavTabs.svelte';

/** The 4 public courses (FR-22). Named here too: a feature never imports another feature. */
export type CourseId = 'alphabet' | 'everyday' | 'school' | 'health';

const COURSES = {
	alphabet: 'course.alphabet',
	everyday: 'course.everyday',
	school: 'course.school',
	health: 'course.health'
} as const;

/** The 4 courses in their order on Home. */
export const COURSE_IDS = Object.keys(COURSES) as CourseId[];

export function courseName(course: CourseId): string {
	return t(COURSES[course]);
}

/**
 * A sign of the app's list in the lesson builder (FR-82): its meaning in the text language. shortcut: the meaning's
 * text key stands for the sign until S2 gives each sign its own ID.
 */
export type PickSign = { word: TextKey; /** Not yet unlocked on the teacher's own map; it can still be picked. */ locked?: boolean };

/**
 * A sign's row: ticked or not; off once 8 are picked (`full`) and it is not one of them (the tray says why); a locked
 * sign that can be picked says so.
 */
export function pickRow(sign: PickSign, picked: readonly TextKey[], full: boolean) {
	const chosen = picked.includes(sign.word);
	const off = full && !chosen;
	const sub: Mark | undefined =
		sign.locked && !off ? { icon: 'lock', tone: 'locked', status: 'locked', text: t('s78.locked') } : undefined;
	return { label: t(sign.word), chosen, off, ...(sub && { sub }) };
}

/** A sign of the app's list in the exam builder (FR-91): its meaning, and whether it is on the camera list (FR-47). */
export type ExamSign = { word: TextKey; camera: boolean };

/** A sign's row: ticked or not; a sign not on the camera list says so (Watch & Pick and Match only). */
export function examRow(sign: ExamSign, picked: readonly TextKey[]) {
	const sub: Mark | undefined = sign.camera ? undefined : { icon: 'camera-off', tone: 'plain', status: 'no-camera', text: t('s82.oncam') };
	return { label: t(sign.word), chosen: picked.includes(sign.word), ...(sub && { sub }) };
}

/** Sign Check is off when signs are picked and none of them is on the camera list (FR-91); the screen says why. */
export function signCheckOff(signs: readonly ExamSign[], picked: readonly TextKey[]): boolean {
	return picked.length > 0 && !signs.some((s) => s.camera && picked.includes(s.word));
}

/** The question types of an exam (FR-91). */
const TYPES = { 'watch-pick': 's82.wp', match: 's82.match', 'sign-check': 's82.sc' } as const;
export type ExamType = keyof typeof TYPES;
export const EXAM_TYPES = Object.keys(TYPES) as ExamType[];

export function typeName(type: ExamType): string {
	return t(TYPES[type]);
}

/** "3 of 5 students done": counted in students, never a percent (FR-108). */
export type Done = { n: number; total: number };

/**
 * A piece of class work as its teacher sees it (FR-81, FR-86, FR-89): a class lesson, published or a draft, with a
 * due date or none; an assigned public lesson, by its course and number; an exam, with its open time. The title is
 * as typed (FR-20); a date is as shown.
 */
export type TeachWork =
	| { kind: 'lesson'; title: string; status: 'published' | 'draft'; date?: string; done?: Done }
	| { kind: 'assigned'; course: CourseId; lesson: number; status: 'assigned'; date: string; done: Done }
	| { kind: 'exam'; title: string; status: 'not-open'; date: string };

/** The work's name: as typed, or "Everyday FSL · Lesson 3" for an assigned public lesson. */
export function workTitle(work: TeachWork): string {
	return work.kind === 'assigned' ? t('s53.a1', { course: courseName(work.course), n: work.lesson }) : work.title;
}

/** The kind and the date in one line: "Class lesson · due Dec 5", "Exam · opens Dec 8, 9:00 AM". */
export function workLine(work: TeachWork): string {
	if (work.kind === 'exam') return t('s53.e1.meta', { date: work.date });
	if (work.kind === 'assigned') return t('s53.a1.meta', { date: work.date });
	return work.date ? t('s53.l1.meta', { date: work.date }) : t('s73b.l2.meta');
}

/** The work's state: an icon and words (NFR-26), with how many students are done. */
export function workMark(work: TeachWork): Mark {
	const done = 'done' in work && work.done ? work.done : { n: 0, total: 0 };
	if (work.status === 'published') return { icon: 'eye', tone: 'plain', status: work.status, text: t('s73b.l1.n', done) };
	if (work.status === 'assigned') return { icon: 'eye', tone: 'plain', status: work.status, text: t('s73b.a1.st', done) };
	if (work.status === 'draft') return { icon: 'pencil', tone: 'plain', status: work.status, text: t('s73b.l2.st') };
	return { icon: 'lock', tone: 'locked', status: work.status, text: t('s53.notopen') };
}

/** The class's section links: Work, Students, Results, Settings. The current one has no callback. */
export function sections(
	current: 'work' | 'students' | 'settings',
	on: { onWork?: () => void; onStudents?: () => void; onResults?: () => void; onClassSettings?: () => void }
): { label: string; icon: string; current?: boolean; onselect?: () => void }[] {
	const all = [
		{ id: 'work', label: t('s73.work'), icon: 'book-open', onselect: on.onWork },
		{ id: 'students', label: t('s73.students'), icon: 'users', onselect: on.onStudents },
		{ id: 'results', label: t('s73.results'), icon: 'clipboard-list', onselect: on.onResults },
		{ id: 'settings', label: t('nav.settings'), icon: 'settings', onselect: on.onClassSettings }
	];
	return all.map(({ id, label, icon, onselect }) => (id === current ? { label, icon, current: true } : { label, icon, onselect }));
}

/** The main tabs on a class page, with Home as this page (a class is reached from Home). */
export function tabs(on: { onPractice: () => void; onProgress: () => void; onSettings: () => void }): Tab[] {
	return [
		{ label: t('nav.home'), icon: 'house', current: true },
		{ label: t('nav.practice'), icon: 'rotate-ccw', onselect: on.onPractice },
		{ label: t('nav.progress'), icon: 'trophy', onselect: on.onProgress },
		{ label: t('nav.settings'), icon: 'settings', onselect: on.onSettings }
	];
}
