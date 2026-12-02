// What the class page and the class work start share: the names of an assigned public lesson and the line under a
// piece of class work. And the rows of an exam's review.
import { t, type TextKey } from '#lib/data/text.svelte.ts';
import type { Mark } from '#lib/ui/mark.ts';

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

/** "7 of 10 right", "Attempt 1 of 2". */
export type Count = { n: number; total: number };

/** One item of an exam, as the review shows it (FR-102). With `to`, a run of items with the same result. */
export type ExamItem = {
	n: number;
	to?: number;
	kind?: 'watch-pick' | 'match' | 'sign-check';
	/** A Sign Check item's sign. */
	sign?: TextKey;
	/** miss: a quiz item answered wrong, with its right `answer`; not-passed: a camera item missed 3 times (FR-101). */
	result: 'right' | 'miss' | 'not-passed' | 'skipped';
	answer?: TextKey;
};

const KINDS = { 'watch-pick': 's58.i1', match: 's58.i2', 'sign-check': 's58.i4' } as const;
const RESULTS = {
	right: { icon: 'circle-check', tone: 'right', key: 'mark.right' },
	miss: { icon: 'x', tone: 'miss', key: 's13.miss' },
	'not-passed': { icon: 'x', tone: 'miss', key: 'mark.notpassed' },
	skipped: { icon: 'skip-forward', tone: 'plain', key: 's58.skipped' }
} as const;

/** An item's row: its name, its result as an icon and words, and whether "Camera was wrong?" shows on it: a missed or
 * skipped camera item (FR-110). */
export function examRow(item: ExamItem): { title: string; mark: Mark; flag: boolean } {
	const r = RESULTS[item.result];
	const sign = item.sign ? t(item.sign) : '';
	return {
		title: item.to ? t('s58.more', { from: item.n, to: item.to }) : t(KINDS[item.kind ?? 'watch-pick'], { n: item.n, sign }),
		mark: { icon: r.icon, tone: r.tone, status: item.result, text: t(r.key, { answer: item.answer ? t(item.answer) : '' }) },
		flag: item.kind === 'sign-check' && (item.result === 'not-passed' || item.result === 'skipped')
	};
}
