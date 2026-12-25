import type { SignId } from '#lib/core/ids.ts';
import { t, type TextKey } from '#lib/data/text.svelte.ts';
import type { CantSeeReason } from '#lib/signcheck/index.ts';
import type { Count, Header, RowSign } from './main.ts';

export const cantSeeKey: Record<CantSeeReason, TextKey> = {
	'no-hand': 's20b.alert.nohand',
	'partly-out': 's20b.alert.partlyout',
	'too-dark': 's20b.alert.toodark',
	'too-far': 's20b.alert.toofar'
};

/** The room is too dark (dark-room-message-1), on every camera screen: the frame's bubble. Its width is the frame's, so the corner says nothing. */
export const darkBubble = () => ({ words: t('cam.dark'), tone: 'dark' as const, corner: 'left' as const });

export type SigningState = {
	header: Header;
	count: Count;
	/** The one sign asked for (FR-41). */
	sign: { id: SignId; word: string };
	/** Which try of this sign (FR-44). */
	tries: Count;
	/** The camera now: it reads "Camera off" once the checker stops (FR-54). */
	camera: 'on' | 'off';
	/** The checker cannot see the hands, for one of four reasons: a plain message, and no try is used (FR-51). */
	cantSee?: CantSeeReason;
	/** The answer matched and the pass is saved: "Nice!" for a moment, then the passed screen (LH-8, F-473). */
	nice?: true;
	/** A Challenge item of 2 or 3 signs in a row, in order, each with its mark (FR-34); `sign` is the one now. */
	row?: RowSign[];
	/** The live camera picture, in memory only (FR-42): null with the stand-in checker, drawn as a plain box. Unset in the
	 * gallery samples: no picture. */
	stream?: MediaStream | null;
};

export type SigningEvents = {
	onClose: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
