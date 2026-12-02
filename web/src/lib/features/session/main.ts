// What the lesson's screens share: the header. It is part of each screen's state, because a Challenge, a Final Quest,
// a practice set and an exam reuse these screens with another header (SCR-27, SCR-30, SCR-37, SCR-56, SCR-62).
import { t, type TextKey } from '#lib/data/text.svelte.ts';

export type Header = {
	/** The lesson's name, such as "Lesson 1 · A to E". */
	title: TextKey;
	/** The lesson part now (FR-26): 0 Learn, 1 Quick Quiz, 2 Sign Check. Left out, the parts are not shown. */
	part?: 0 | 1 | 2;
	/** The offline chip (FR-125). */
	offline?: boolean;
	/** The "Camera off" chip, when a camera step cannot use the camera or the demo plays (FR-54). */
	cameraOff?: boolean;
	/** A Challenge or a Final Quest run of these screens (SCR-27, SCR-30): it names the close button and counts items.
	 * A practice set (SCR-37, FR-69): "Practice: no points", and it counts signs. Left out, a lesson. */
	run?: 'challenge' | 'final' | 'practice';
	/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up. */
	backup?: 'on-phone' | 'backed-up';
};

/** "Sign 2 of 5", "Question 4 of 5". */
export type Count = { n: number; total: number };

/** One sign of signs in a row (FR-34): each is checked on its own, so each has its own mark. */
export type RowSign = { sign: TextKey; mark: 'passed' | 'now' | 'up-next' };

/** The count line's words: a lesson's own ("Sign 2 of 5"), "Item 12 of 20" in a Challenge or a Final Quest, or a
 * practice set's "Sign 2 of 5". */
export const countKey = (header: Header, lesson: TextKey): TextKey =>
	header.run === 'practice' ? 's37.count' : header.run ? 'fq.count' : lesson;

/** In a Final Quest every "Skip for now" says first that a skip counts as not passed (FR-38). */
export const skipWords = (header: Header): { sub?: string; note?: string } =>
	header.run === 'final' ? { sub: t('s30.skipsub'), note: t('s30.note') } : {};
