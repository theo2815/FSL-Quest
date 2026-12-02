import type { TextKey } from '#lib/data/text.svelte.ts';
import type { ExamType } from './main.ts';

/** A date and a time as the fields hold them (YYYY-MM-DD, HH:MM), in Philippine time (FR-93). */
export type When = { date: string; time: string };

/** What the teacher set, handed over with Publish and Save changes; the numbers as the number fields hold them. */
export type ExamRules = {
	/** The time limit in minutes (FR-92). */
	limit: string;
	opens: When;
	closes: When;
	/** Attempts for each student; the best counts (FR-94, FR-104). */
	attempts: string;
	/** Each student gets the questions in another order (FR-95). */
	shuffle: boolean;
};

export type ExamRulesState = ExamRules &
	(
		| {
				/**
				 * new: before it is published; close-before-open: the close time is before the open time, said at the
				 * close date (FR-93, NFR-33); offline: publishing needs internet, and what was set stays (FR-125).
				 */
				status: 'new' | 'close-before-open' | 'offline';
		  }
		| {
				/** open: after the open time; the signs, the question types and the time limit are locked (FR-103). */
				status: 'open';
				/** The exam's name, as typed (FR-20). */
				title: string;
				/** The close time as shown, such as "Dec 8, 5:00 PM". */
				closesAt: string;
				signs: TextKey[];
				types: ExamType[];
		  }
	);

export type ExamRulesEvents = {
	onBack: () => void;
	onPublish: (rules: ExamRules) => void;
	/** Once open: the close time or the attempts changed. */
	onSave: (rules: ExamRules) => void;
	/** "Cancel exam" opens its confirm (SCR-84, FR-130). */
	onCancelExam: () => void;
};
