// What the class page and the class work start share: the names of an assigned public lesson and the line under a
// piece of class work. And the rows of an exam's review and of My results.
import type { SignId } from '#lib/core/ids.ts';
import { t } from '#lib/data/text.svelte.ts';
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

/** An assigned public lesson's name: its course and number, "Everyday FSL · Lesson 3" (FR-89, FR-90). */
export function publicLesson(course: CourseId, n: number): string {
	return t('s53.a1', { course: t(COURSES[course]), n });
}

/** A class lesson, an assigned public lesson or an exam (FR-81). */
export type WorkKind = 'lesson' | 'assigned' | 'exam';
/** The state of a piece of class work on the class page (FR-81, FR-85). */
export type WorkStatus = 'not-started' | 'not-open' | 'late' | 'completed';

/** The kind and the date in one line: "Class lesson · due Dec 5", "Exam · opens Dec 8, 9:00 AM". */
export function workLine(kind: WorkKind, status: WorkStatus, date: string): string {
	if (kind === 'exam') return t('s53.e1.meta', { date });
	if (kind === 'assigned') return t('s53.a1.meta', { date });
	if (status === 'completed') return t('s53.l0.meta', { date });
	return t(status === 'late' ? 's53.l2.meta' : 's53.l1.meta', { date });
}

const MARKS = {
	'not-started': { icon: 'circle', key: 'mark.notstarted', tone: 'plain' },
	'not-open': { icon: 'lock', key: 's53.notopen', tone: 'locked' },
	// A passed due date is said in words, warm, and the work can still be done (suggested in the mockup).
	late: { icon: 'triangle-exclamation-point', key: 's53.late', tone: 'miss' },
	completed: { icon: 'circle-check', key: 'mark.completed', tone: 'right' }
} as const;

/** The work's state: an icon and words (NFR-26). */
export function workMark(status: WorkStatus): Mark {
	const m = MARKS[status];
	return { icon: m.icon, tone: m.tone, status, text: t(m.key) };
}

/** A sign: its ID (NFR-49) and its meaning, already in the text language. Named here too: a feature never imports another
 * feature. */
export type SignRef = { id: SignId; word: string };

/** "7 of 10 right", "Attempt 1 of 2". */
export type Count = { n: number; total: number };

/** One item of an exam, as the review shows it (FR-102). With `to`, a run of items with the same result. */
export type ExamItem = {
	n: number;
	to?: number;
	kind?: 'watch-pick' | 'match' | 'sign-check';
	/** A Sign Check item's sign. */
	sign?: SignRef;
	/** miss: a quiz item answered wrong, with its right `answer`; not-passed: a camera item missed 3 times (FR-101). */
	result: 'right' | 'miss' | 'not-passed' | 'skipped';
	answer?: SignRef;
};

const KINDS = { 'watch-pick': 's58.i1', match: 's58.i2', 'sign-check': 's58.i4' } as const;
const RESULTS = {
	right: { icon: 'circle-check', tone: 'right', key: 'mark.right' },
	miss: { icon: 'x', tone: 'miss', key: 's13.miss' },
	'not-passed': { icon: 'x', tone: 'miss', key: 'mark.notpassed' },
	skipped: { icon: 'skip-forward', tone: 'plain', key: 's58.skipped' }
} as const;

/** An item's row: its name, its result as an icon and words, and whether "Report a camera miss" shows on it: a missed or
 * skipped camera item (FR-110). */
export function examRow(item: ExamItem): { title: string; mark: Mark; flag: boolean } {
	const r = RESULTS[item.result];
	const sign = item.sign?.word ?? '';
	return {
		title: item.to ? t('s58.more', { from: item.n, to: item.to }) : t(KINDS[item.kind ?? 'watch-pick'], { n: item.n, sign }),
		mark: { icon: r.icon, tone: r.tone, status: item.result, text: t(r.key, { answer: item.answer?.word ?? '' }) },
		flag: item.kind === 'sign-check' && (item.result === 'not-passed' || item.result === 'skipped')
	};
}

/** An item of class work the teacher or the student noted, as My results shows it (SCR-61). A class lesson's camera
 * item has no number. */
export type NotedItem = {
	n?: number;
	sign: SignRef;
	/** teacher-pass: FR-111; redo, excused: FR-100; flagged: sent, waiting for the teacher (FR-110). */
	note: 'teacher-pass' | 'redo' | 'excused' | 'flagged';
};

const NOTES = {
	'teacher-pass': { icon: 'circle-check', tone: 'right', key: 's61.tpass', why: 's61.tpass.why' },
	redo: { icon: 'refresh-cw', tone: 'plain', key: 's61.redo', why: undefined },
	excused: { icon: 'circle-dashed', tone: 'plain', key: 's61.excused', why: 's61.excused.why' },
	flagged: { icon: 'flag', tone: 'plain', key: 's61.flagwait', why: undefined }
} as const;

/** A noted item's row: its name, the decision as an icon and words, and why. */
export function notedRow(item: NotedItem): { title: string; mark: Mark; why?: string } {
	const m = NOTES[item.note];
	const sign = item.sign.word;
	return {
		title: item.n ? t('s58.i4', { n: item.n, sign }) : t('s61.l2.sc', { sign }),
		mark: { icon: m.icon, tone: m.tone, status: item.note, text: t(m.key) },
		why: m.why && t(m.why)
	};
}

/** A piece of class work on My results (FR-113): an exam's best attempt and its items right, or a class lesson and
 * how far it is done. */
export type WorkResult = { title: string; items: NotedItem[] } & (
	| { kind: 'exam'; attempts: number; result: Count; /** Items the teacher excused (FR-100). */ out?: number }
	| { kind: 'lesson'; done?: 'completed' | 'mastered' }
);

const DONE = {
	completed: { icon: 'circle-check', key: 'mark.completed' },
	mastered: { icon: 'star', key: 'mark.mastered' }
} as const;

/** A piece of work's kind line, its count of items right (never a percent), and a finished lesson's mark. A count
 * that holds a teacher's pass says so (FR-112); an excused item is left out (FR-100). */
export function resultLines(work: WorkResult): { meta: string; count?: string; mark?: Mark } {
	if (work.kind === 'lesson') {
		const d = work.done && DONE[work.done];
		return { meta: t('s61.l2.meta'), mark: d && { icon: d.icon, tone: 'right', status: work.done, text: t(d.key) } };
	}
	const pass = work.items.some((i) => i.note === 'teacher-pass');
	return {
		meta: work.attempts === 1 ? t('s61.e1.meta') : t('s61.e0.meta', { n: work.attempts }),
		count: work.out
			? t(pass ? 's61.e0.res.tpass' : 's61.e0.res', { ...work.result, out: work.out })
			: t(pass ? 's61.res.tpass' : 's57.res', work.result)
	};
}

/** An item the teacher allowed again: it has a "Redo item" button (FR-100). */
export const redoable = (item: NotedItem): item is NotedItem & { n: number } => item.note === 'redo' && item.n !== undefined;

/** "Needs you" at the top of My results (AF-39): every item the teacher allowed again, with its work's place and title. */
export function needsYou(results: WorkResult[]): { w: number; work: string; item: NotedItem & { n: number } }[] {
	return results.flatMap((work, w) => work.items.filter(redoable).map((item) => ({ w, work: work.title, item })));
}

/** The student's own row on the leaderboard says how many points take them one place up (FR-105). No other row says
 * anything, and nothing on the top row or on a tie. */
export function reachLine(board: { points: number; you?: boolean }[], i: number): string | undefined {
	const gap = i > 0 ? board[i - 1].points - board[i].points : 0;
	if (!board[i].you || gap <= 0) return undefined;
	return gap === 1 ? t('s59.reach.one', { rank: i }) : t('s59.reach', { n: gap, rank: i });
}

/** A row's points; one point in the singular (AF-45c). */
export const pointsText = (n: number): string => (n === 1 ? t('s59.points.one') : t('s59.points', { n }));

/** The class's section links (SCR-53, SCR-59, SCR-61): Class work, the leaderboard only while the teacher leaves it on
 * (FR-107), My results. The current one has no callback. */
export function sections(
	current: 'work' | 'board' | 'results',
	board: boolean,
	on: { onWork?: () => void; onLeaderboard?: () => void; onResults?: () => void }
): { label: string; icon: string; current?: boolean; onselect?: () => void }[] {
	const all = [
		{ id: 'work', label: t('s53.work'), icon: 'book-open', onselect: on.onWork },
		...(board ? [{ id: 'board', label: t('s53.board'), icon: 'trophy', onselect: on.onLeaderboard }] : []),
		{ id: 'results', label: t('s53.results'), icon: 'clipboard-list', onselect: on.onResults }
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
