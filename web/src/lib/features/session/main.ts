// What the lesson's screens share: the header. It is part of each screen's state, because a Challenge, a Final Quest,
// a practice set and an exam reuse these screens with another header (SCR-27, SCR-30, SCR-37, SCR-56, SCR-62).
import type { TextKey } from '#lib/data/text.svelte.ts';

export type Header = {
	/** The lesson's name, such as "Lesson 1 · A to E". */
	title: TextKey;
	/** The lesson part now (FR-26): 0 Learn, 1 Quick Quiz, 2 Sign Check. Left out, the parts are not shown. */
	part?: 0 | 1 | 2;
	/** The offline chip (FR-125). */
	offline?: boolean;
	/** The "Camera off" chip, when a camera step cannot use the camera or the demo plays (FR-54). */
	cameraOff?: boolean;
};

/** "Sign 2 of 5", "Question 4 of 5". */
export type Count = { n: number; total: number };
