// What the class page and the class work start share: the names of an assigned public lesson and the line under a
// piece of class work.
import { t } from '#lib/data/text.svelte.ts';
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
