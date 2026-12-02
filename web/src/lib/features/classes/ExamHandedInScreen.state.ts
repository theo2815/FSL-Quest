import type { Count } from './main.ts';

export type ExamHandedInState = {
	/** The exam's title as typed (FR-20). */
	title: string;
	/** Items right of how many, never a percent (FR-102). */
	result: Count;
	/** How many camera items are "Skipped (camera)" (FR-99). */
	skipped: number;
	/** This attempt of how many; the best counts (FR-94, FR-104). Left out, not shown. */
	attempt?: Count;
	/** When the answers open, as it is shown ("Dec 8, 5:00 PM"; FR-102). A sample value until S2. */
	reviewOpens: string;
	/** Time ran out, so the answers so far were handed in by themselves (FR-98). */
	timeUp?: boolean;
	/** Sent to the teacher, or saved and waiting for the internet (FR-97, FR-122). */
	sent: boolean;
	/** The offline chip (FR-125). */
	offline?: boolean;
	/** A camera item was missed or skipped, so "Camera was wrong?" shows (FR-110). */
	flaggable?: boolean;
};

export type ExamHandedInEvents = {
	/** "Back to class". */
	onBack: () => void;
	/** "Camera was wrong?" (SCR-60). */
	onFlag: () => void;
};
