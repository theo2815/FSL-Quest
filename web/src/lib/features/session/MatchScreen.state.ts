import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

/** A sign or a meaning: a right pair, not a pair, or the first tap of a pair waiting for the second. A sign's `photo`:
 * its picture is a photo (a still letter), not a video. */
export type MatchItem = { id: SignId; label: string; mark?: 'right' | 'miss'; chosen?: boolean; photo?: boolean; photoSrc?: string };

export type MatchState = {
	header: Header;
	/** Which question of the quiz's 5 (FR-128). */
	count: Count;
	/** Each sign names its small signer box ("Sign 1"), or a draft sign's stand-in label (FR-28). */
	signs: MatchItem[];
	meanings: MatchItem[];
};

export type MatchEvents = {
	onClose: () => void;
	/** Tap a sign, then its meaning. */
	onPick: (side: 'sign' | 'meaning', index: number) => void;
	/** Shown once every sign and meaning has its mark. */
	onNext: () => void;
};
