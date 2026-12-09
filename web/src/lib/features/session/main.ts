// What the lesson's screens share: the header. It is part of each screen's state, because a Challenge, a Final Quest,
// a practice set and an exam reuse these screens with another header (SCR-27, SCR-30, SCR-37, SCR-56, SCR-62).
import { t, type TextKey } from '#lib/data/text.svelte.ts';
import type { SignId } from '#lib/core/ids.ts';
import { numbers } from '#lib/data/rules.ts';

export type Header = {
	/** The lesson's name, such as "Lesson 1 · A to E", or a teacher's title as typed (FR-20), such as an exam's.
	 * `typed` is also a lesson's name from the content, in the text language. */
	title: TextKey | { typed: string };
	/** The lesson part now (FR-26): 0 Learn, 1 Quick Quiz, 2 Sign Check. Left out, the parts are not shown. */
	part?: 0 | 1 | 2;
	/** This lesson, Challenge or Final Quest has no camera step; the camera list is empty (FR-48). */
	noCamera?: true;
	/** The offline chip (FR-125). */
	offline?: boolean;
	/** The "Camera off" chip while a camera step has no live camera (FR-54). */
	cameraOff?: boolean;
	/** A Challenge or a Final Quest run of these screens (SCR-27, SCR-30): it names the close button and counts items.
	 * A practice set (SCR-37, FR-69): "Practice: no points", and it counts signs. An exam (SCR-56): no close button
	 * while the timer runs. A redo of one exam item (SCR-62, FR-100): no timer. Left out, a lesson. */
	run?: 'challenge' | 'final' | 'practice' | 'exam' | 'redo';
	/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up. */
	backup?: 'on-phone' | 'backed-up';
	/** An exam's countdown, always in view (FR-98): the seconds left of its time limit. A sample holds a fixed value;
	 * a screen never reads the clock. */
	timer?: { left: number; limit: number };
};

/** A lesson's header from the lesson holder: its name from the content, the part now (0 Learn, 1 the quiz and after,
 * 2 Sign Check), the camera chip, and a guest's results stay on this phone (FR-126). */
export const lessonHeader = (a: { name: string; part: 0 | 1 | 2; noCamera: boolean; offline: boolean; cameraOff?: boolean }): Header => ({
	title: { typed: a.name },
	part: a.part,
	noCamera: a.noCamera ? true : undefined,
	offline: a.offline,
	cameraOff: a.cameraOff,
	backup: 'on-phone'
});

/** The lesson's parts (FR-26): Learn, Quick Quiz, and Sign Check unless the lesson has no camera step. */
export const lessonParts = (header: Header): readonly ('learn' | 'quiz' | 'check')[] =>
	header.noCamera ? ['learn', 'quiz'] : ['learn', 'quiz', 'check'];

/** "Sign 2 of 5", "Question 4 of 5". */
export type Count = { n: number; total: number };

/** One sign of signs in a row (FR-34): each is checked on its own, so each has its own mark. */
export type RowSign = { id: SignId; sign: string; mark: 'passed' | 'now' | 'up-next' };

/** The top bar's title: the app's own words in the text language, a teacher's as typed (FR-20). */
export const headerTitle = (header: Header): string =>
	typeof header.title === 'string' ? t(header.title) : header.title.typed;

/** The count line's words: a lesson's own ("Sign 2 of 5"), "Item 12 of 20" in a Challenge, a Final Quest or an exam,
 * or a practice set's "Sign 2 of 5". */
export const countKey = (header: Header, lesson: TextKey): TextKey =>
	header.run === 'practice' ? 's37.count' : header.run ? 'fq.count' : lesson;

/** Before the skip, it says what a skip records: in a Final Quest that it counts as not passed (FR-38); in an exam
 * that it is saved as "Skipped (camera)" (FR-99); in a redo that the item stays skipped (FR-100). */
export const skipWords = (header: Header): { sub?: string; note?: string } =>
	header.run === 'final'
		? { sub: t('s30.skipsub'), note: t('s30.note') }
		: header.run === 'exam'
			? { sub: t('s56.skipsub') }
			: header.run === 'redo'
				? { sub: t('s62.skipsub') }
				: {};

/** No character from the start of an exam to the end of its timer, nor on a redo of an exam item (screens-class). */
export const withBao = (header: Header): boolean => header.run !== 'exam' && header.run !== 'redo';

/** The countdown chip: "12:40 left"; from one minute left it is the last minute, said in words as well as by its own
 * chip look, and the numbers stay (OS-22): "Last minute: 0:58". */
export function countdown(left: number): { status: 'time-left' | 'last-minute'; text: string } {
	const time = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
	return left <= numbers.limits.lastMinuteSeconds ? { status: 'last-minute', text: t('s56.last', { time }) } : { status: 'time-left', text: t('s56.time', { time }) };
}

/** The hand-in confirm's count of the items with no answer yet (OS-21). */
export const handInLine = (unanswered: number, total: number): string =>
	unanswered ? t('s56h.left', { n: unanswered, total }) : t('s56h.all');
