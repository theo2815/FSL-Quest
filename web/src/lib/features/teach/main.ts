// What the teacher's class screens share: a piece of class work's line and state, an assigned public lesson's name,
// a course's name, a sign row of the lesson builder, the class's section links and the main tabs.
import type { SignId } from '#lib/core/ids.ts';
import { dateWords, oneLine, t } from '#lib/data/text.svelte.ts';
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

/** A sign: its ID (NFR-49) and its meaning, already in the text language. Named here too: a feature never imports another
 * feature. */
export type SignRef = { id: SignId; word: string };

/** A sign of the app's list in the lesson builder (FR-82). */
export type PickSign = SignRef & { /** Not yet unlocked on the teacher's own map; it can still be picked. */ locked?: boolean };

/**
 * A sign's row: ticked or not; off once 8 are picked (`full`) and it is not one of them (a line at the top says why); a locked
 * sign that can be picked says so.
 */
export function pickRow(sign: PickSign, picked: readonly SignId[], full: boolean) {
	const chosen = picked.includes(sign.id);
	const off = full && !chosen;
	const sub: Mark | undefined =
		sign.locked && !off ? { icon: 'lock', tone: 'locked', status: 'locked', text: t('s78.locked') } : undefined;
	return { label: sign.word, chosen, off, ...(sub && { sub }) };
}

/** A course's "Select all" (SCR-78): its signs not yet picked, in list order, only as many as still fit in the 8. */
export function selectAll(signs: readonly PickSign[], picked: readonly SignId[]): SignId[] {
	return signs
		.map((s) => s.id)
		.filter((id) => !picked.includes(id))
		.slice(0, Math.max(0, 8 - picked.length));
}

/** A sign of the app's list in the exam builder (FR-91): its meaning, and whether it is on the camera list (FR-47). */
export type ExamSign = SignRef & { camera: boolean };

/** A sign's row: ticked or not; a sign not on the camera list says so (Watch & Pick and Match only). */
export function examRow(sign: ExamSign, picked: readonly SignId[]) {
	const sub: Mark | undefined = sign.camera ? undefined : { icon: 'camera-off', tone: 'plain', status: 'no-camera', text: t('s82.oncam') };
	return { label: sign.word, chosen: picked.includes(sign.id), ...(sub && { sub }) };
}

/** Sign Check is off when signs are picked and none of them is on the camera list (FR-91); the screen says why. */
export function signCheckOff(signs: readonly ExamSign[], picked: readonly SignId[]): boolean {
	return picked.length > 0 && !signs.some((s) => s.camera && picked.includes(s.id));
}

/** The question types of an exam (FR-91). */
const TYPES = { 'watch-pick': 's82.wp', match: 's82.match', 'sign-check': 's82.sc' } as const;
export type ExamType = keyof typeof TYPES;
export const EXAM_TYPES = Object.keys(TYPES) as ExamType[];

export function typeName(type: ExamType): string {
	return t(TYPES[type]);
}

/** The tray's count of camera items: the picked signs on the camera list, while Sign Check is ticked (FR-47). */
export function cameraCount(signs: readonly ExamSign[], picked: readonly SignId[], types: readonly ExamType[]): string {
	const cam = types.includes('sign-check') ? picked.filter((id) => signs.some((s) => s.camera && s.id === id)).length : 0;
	return t('s82.cam', { cam, off: picked.length - cam });
}

type At = { date: string; time: string };

/** A date and time as the fields hold them (YYYY-MM-DD, HH:MM), in words: "Thu, Dec 10, 9:00 AM" (FR-93). Empty: ''. */
export function whenWords({ date, time }: At): string {
	const [h, m] = time.split(':').map(Number);
	if (!dateWords(date) || !(h >= 0 && m >= 0)) return '';
	return oneLine(`${dateWords(date)}, ${((h + 11) % 12) + 1}:${String(m).padStart(2, '0')} ${h < 12 ? 'AM' : 'PM'}`);
}

/** The exam is open for less time than its time limit. Both times are Philippine time, so no zone is needed. */
export function windowShort(rules: { limit: string; opens: At; closes: At }): boolean {
	const at = (w: At) => Date.parse(`${w.date}T${w.time}Z`);
	return (at(rules.closes) - at(rules.opens)) / 60_000 < Number(rules.limit);
}

/** "3 of 5 students done": counted in students, never a percent (FR-108). */
export type Done = { n: number; total: number };

/** Due within the next days, or past its due date: handed in, since a feature never reads the clock. */
export type Due = 'soon' | 'overdue';

/**
 * A piece of class work as its teacher sees it (FR-81, FR-86, FR-89): a class lesson, published or a draft, with a
 * due date or none; an assigned public lesson, by its course and number; an exam, with its open time. The title is
 * as typed (FR-20); a date is as shown.
 */
export type TeachWork =
	| { kind: 'lesson'; title: string; status: 'published' | 'draft'; date?: string; done?: Done; due?: Due }
	| { kind: 'assigned'; course: CourseId; lesson: number; status: 'assigned'; date: string; done: Done; due?: Due }
	| { kind: 'exam'; title: string; status: 'not-open'; date: string };

/** What names a piece of class work: its title as typed (FR-20), or an assigned public lesson's course and number. */
export type WorkName = { kind: 'lesson' | 'exam'; title: string } | { kind: 'assigned'; course: CourseId; lesson: number };

/** The work's name: as typed, or "Everyday FSL · Lesson 3" for an assigned public lesson. */
export function workTitle(work: WorkName): string {
	return work.kind === 'assigned' ? t('s53.a1', { course: courseName(work.course), n: work.lesson }) : work.title;
}

const KINDS = { lesson: 's73.t.lesson', assigned: 's73.t.assigned', exam: 's73.t.exam' } as const;

/** The work's state: an icon and words (NFR-26). */
export function workMark(work: TeachWork): Mark {
	if (work.status === 'published') return { icon: 'eye', tone: 'plain', status: work.status, text: t('s73.st.pub') };
	if (work.status === 'assigned') return { icon: 'eye', tone: 'plain', status: work.status, text: t('s73.st.asg') };
	if (work.status === 'draft') return { icon: 'pencil', tone: 'plain', status: work.status, text: t('s73b.l2.st') };
	return { icon: 'lock', tone: 'locked', status: work.status, text: t('s53.notopen') };
}

const DUE = {
	soon: { icon: 'timer', tone: 'plain', status: 'due-soon', key: 's73.soon' },
	overdue: { icon: 'timer', tone: 'miss', status: 'overdue', key: 's73.late' }
} as const;

/**
 * The work as a row of the class page's table (SCR-73, AF-41): its title, kind, date, state with a due-soon or overdue
 * mark, how many students are done as words and a bar, counted in students, never a percent (FR-108), and "Open", to
 * its builder or its results, in a column of its own so it lines up on every row.
 */
export function workRow(work: TeachWork, onclick?: () => void) {
	const date = work.kind === 'exam' ? t('s73.d.opens', { date: work.date }) : work.date ? t('s73.d.due', { date: work.date }) : t('s73.d.none');
	const marks: Mark[] = [workMark(work)];
	// A due mark only on work students can see that has a due date, so it never contradicts "No due date" or a draft.
	if ('due' in work && work.due && work.date && work.status !== 'draft') {
		const { key, ...mark } = DUE[work.due];
		marks.push({ ...mark, text: t(key) });
	}
	const done = 'done' in work && work.done && work.done.total > 0 ? work.done : undefined; // no bar before anyone joins
	const action = { label: t('s88.open'), icon: 'arrow-right', ...(onclick && { onclick }) };
	return {
		head: workTitle(work),
		cells: [t(KINDS[work.kind]), date, { marks }, done ? { progress: { value: done.n, max: done.total, text: t('s73.done', done) } } : '', { action }]
	};
}

/** The class's section links: Work, Students, Results, Class settings. The current one has no callback. */
export function sections(
	current: 'work' | 'students' | 'results' | 'settings',
	on: { onWork?: () => void; onStudents?: () => void; onResults?: () => void; onClassSettings?: () => void }
): { label: string; icon: string; current?: boolean; onselect?: () => void }[] {
	const all = [
		{ id: 'work', label: t('s73.work'), icon: 'book-open', onselect: on.onWork },
		{ id: 'students', label: t('s73.students'), icon: 'users', onselect: on.onStudents },
		{ id: 'results', label: t('s73.results'), icon: 'clipboard-list', onselect: on.onResults },
		{ id: 'settings', label: t('s73.clsettings'), icon: 'settings', onselect: on.onClassSettings }
	];
	return all.map(({ id, label, icon, onselect }) => (id === current ? { label, icon, current: true } : { label, icon, onselect }));
}

/**
 * A student's result on one piece of class work (FR-108): its state, or for an exam the best attempt as items right,
 * with how many camera items were skipped. Never a percent.
 */
export type WorkResult =
	| { status: 'not-started' | 'in-progress' | 'completed' | 'mastered' }
	| { status: 'best'; right: number; total: number; skipped?: number };

const STATES = {
	'not-started': { icon: 'circle', key: 'mark.notstarted', tone: 'plain' },
	'in-progress': { icon: 'circle-dot', key: 'mark.inprogress', tone: 'plain' },
	completed: { icon: 'circle-check', key: 'mark.completed', tone: 'right' },
	mastered: { icon: 'star', key: 'mark.mastered', tone: 'right' }
} as const;

const skippedMark = (n: number): Mark => ({ icon: 'camera-off', tone: 'plain', status: 'skipped', text: t('s87.skip1', { n }) });

/** A result cell of the class progress (SCR-87): an icon and words for each state, skipped camera items marked. */
export function resultMarks(result: WorkResult): Mark[] {
	if (result.status !== 'best') {
		const { icon, key, tone } = STATES[result.status];
		return [{ icon, tone, status: result.status, text: t(key) }];
	}
	// A score takes the trophy, never the star, which means Mastered and lesson stars (AF-14, AF-43).
	const best: Mark = { icon: 'trophy', tone: 'plain', status: 'best', text: t('s57.res', { n: result.right, total: result.total }) };
	return result.skipped ? [best, skippedMark(result.skipped)] : [best];
}

/** A student the teacher follows up on the class progress (SCR-87): some work not started, or a camera item skipped. */
export function needsLook(results: WorkResult[]): boolean {
	return results.some((r) => r.status === 'not-started' || (r.status === 'best' && !!r.skipped));
}

/** What an exam's results note for one student (SCR-88): skipped camera items, a late attempt (NFR-42), extra attempts (NFR-43). */
export function examNotes(s: { skipped: number; late: boolean; extra: number }): Mark[] {
	const notes: Mark[] = [];
	if (s.skipped) notes.push(skippedMark(s.skipped));
	if (s.late) notes.push({ icon: 'timer', tone: 'plain', status: 'late', text: t('s88.late') });
	if (s.extra) notes.push({ icon: 'info', tone: 'plain', status: 'extra', text: t('s88.extra', { n: s.extra }) });
	return notes.length ? notes : [{ icon: 'circle-check', tone: 'plain', status: 'none', text: t('s88.nonotes') }];
}

/** A camera item the teacher checks: flagged "camera was wrong" (FR-110), not passed, or skipped (FR-111). */
export type ItemStatus = 'flagged' | 'not-passed' | 'skipped';

const ITEMS = {
	flagged: { icon: 'flag', key: 's89.flagged', tone: 'plain' },
	'not-passed': { icon: 'circle-dashed', key: 'mark.notpassed', tone: 'miss' },
	skipped: { icon: 'camera-off', key: 's58.skipped', tone: 'plain' }
} as const;

export function itemMark(status: ItemStatus): Mark {
	const { icon, key, tone } = ITEMS[status];
	return { icon, tone, status, text: t(key) };
}

/** A camera item by its work and sign; an exam's also by its number: "Alphabet Check 1 · item 4 · Sign Check: A". */
export function itemLine(item: { work: WorkName; n?: number; sign: SignRef }): string {
	const work = workTitle(item.work);
	const sign = item.sign.word;
	return item.n === undefined ? t('s90.item', { work, sign }) : t('s89.e4', { work, n: item.n, sign });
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
