import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';

export type WatchPickState = {
	header: Header;
	/** Which question of the quiz's 5 (FR-128). */
	count: Count;
	/** The options, such as letters. After the answer each may carry its mark: the pick that was right, the pick that
	 * was not, and the right answer (FR-29). */
	options: { label: TextKey; mark?: 'right' | 'miss' | 'answer' }[];
	/** Set once answered: right or wrong, with the right answer, shows at once (FR-29). */
	result?: { right: boolean; answer: TextKey };
	/** An exam reopened after the app closed: the timer kept running, and it goes on at `count`, the next unanswered
	 * item (NFR-41). */
	resumed?: boolean;
};

export type WatchPickEvents = {
	onClose: () => void;
	/** One tap answers. */
	onPick: (index: number) => void;
	/** The next question, once answered. */
	onNext: () => void;
	/** An exam's "Hand in now", in its last minute (FR-98). */
	onHandIn: () => void;
};
