import type { Count, ExamItem } from './main.ts';

export type ExamReviewState = {
	/** The exam's title as typed (FR-20). */
	title: string;
	/** Items right of how many, never a percent (FR-102). */
	result: Count;
	/** Before the close time: when the answers open ("Dec 8, 5:00 PM"), and only the result shows (FR-102).
	 * A sample value until S5: the class screens' state holders fill it with dateTimeWords. */
	opens?: string;
	/** After the close time: each item and its result. */
	items: ExamItem[];
};

export type ExamReviewEvents = {
	/** Back to the class page. */
	onBack: () => void;
	/** "Report a camera miss" on a missed or skipped camera item, by its number (SCR-60, FR-110). */
	onFlag: (item: number) => void;
};
