import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

export type WatchPickState = {
	header: Header;
	/** Which question of the quiz's 5 (FR-128). */
	count: Count;
	/** The box's words: the signer photo or video of this question, or a draft sign's stand-in label (FR-28). */
	box: string;
	/** The sign's picture is a photo, not a video. */
	photo?: boolean;
	/** The quiz photo's path when one exists (e.g. "media/alphabet/a-quiz.webp"). */
	photoSrc?: string;
	/** The options, such as letters. After the answer each may carry its mark: the pick that was right, the pick that
	 * was not, and the right answer (FR-29). */
	options: { id: SignId; label: string; mark?: 'right' | 'miss' | 'answer' }[];
	/** Set once answered: right or wrong, with the right answer, shows at once (FR-29). */
	result?: { right: boolean; answer: string };
	/** An exam reopened after the app closed: the timer kept running, and it goes on at `count`, the next unanswered
	 * item (NFR-41). */
	resumed?: boolean;
	/** An exam item's answer, once tapped: the option's index. It shows as chosen, with no right or wrong, and is saved
	 * as given (NFR-41). */
	chosen?: number;
};

export type WatchPickEvents = {
	onClose: () => void;
	/** One tap answers. */
	onPick: (index: number) => void;
	/** The next question, once answered. */
	onNext: () => void;
};
