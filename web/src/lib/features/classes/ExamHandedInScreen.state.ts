import type { Count, ExamItem } from './main.ts';

export type ExamHandedInState = {
	/** The exam's title as typed (FR-20). */
	title: string;
	/** Items right of how many, never a percent (FR-102). */
	result: Count;
	/** How many camera items are "Skipped (camera)" (FR-99). */
	skipped: number;
	/** This attempt of how many; the best counts (FR-94, FR-104). Left out, not shown. */
	attempt?: Count;
	/** When the answers open, as it is shown ("Dec 8, 5:00 PM"; FR-102).
	 * A sample value until S5: the class screens' state holders fill it with dateTimeWords. */
	reviewOpens: string;
	/** Time ran out, so the answers so far were handed in by themselves, and the item on screen counts as not
	 * answered (FR-98). */
	timeUp?: boolean;
	/** Sent to the teacher, or saved and waiting for the internet (FR-97, FR-122). */
	sent: boolean;
	/** The offline chip (FR-125). */
	offline?: boolean;
	/** The missed or skipped camera items, each named with its own "Report a camera miss" (FR-110). The review list stays
	 * locked until the close time (FR-102). */
	flag?: ExamItem[];
};

export type ExamHandedInEvents = {
	/** "Back to class". */
	onBack: () => void;
	/** "Report a camera miss" on one camera item, by its number (SCR-60). */
	onFlag: (item: number) => void;
};
