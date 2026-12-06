import type { Count } from './main.ts';

export type ExamStartState = {
	/** The class name and the exam's title as typed (FR-20). */
	className: string;
	title: string;
	/** open: Start shows (FR-93, FR-94); not-open: it is on this phone and stays locked until its open time (FR-96);
	 * not-downloaded: it is not on this phone and the phone is offline (FR-96); cancelled by the teacher (FR-130);
	 * closed: past its close time, or no attempts left (FR-93, FR-94), so the review opens (FR-102). */
	status: 'open' | 'not-open' | 'not-downloaded' | 'cancelled' | 'closed';
	/** As it is shown, such as "Dec 8, 5:00 PM": when it closes (open), opens (not-open) or closed (closed).
	 * A sample value until S5: the class screens' state holders fill it with dateTimeWords. */
	date: string;
	/** The time limit in minutes (FR-92) and how many items. */
	minutes: number;
	items: number;
	/** Attempts used and allowed; the best counts (FR-94, FR-104). */
	attempts: { used: number; allowed: number };
	/** closed: the best attempt's items right (FR-104); left out when no attempt was made. */
	best?: Count;
	/** The offline chip (FR-125). */
	offline?: boolean;
};

export type ExamStartEvents = {
	/** Back to the class page. */
	onBack: () => void;
	/** "Start": the first item, and the timer starts at once (SCR-56). */
	onStart: () => void;
	/** "See my answers", after the close time (SCR-58). */
	onReview: () => void;
	/** "Check again" while the exam is not on this device: looks for it once more (FR-96). */
	onCheck: () => void;
};
