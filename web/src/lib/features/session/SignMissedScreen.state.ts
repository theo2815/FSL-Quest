import type { TextKey } from '#lib/data/text.svelte.ts';
import type { SignId } from '#lib/core/ids.ts';
import type { Hint } from '#lib/signcheck/index.ts';
import type { Count, Header } from './main.ts';

export const hintKey: Record<Hint, TextKey> = {
	light: 's22.hint.light',
	distance: 's22.hint.distance',
	slower: 's22.hint.slower',
	move: 's22.hint.move'
};

export type SignMissedState = {
	header: Header;
	count: Count;
	/** The sign that was asked for, and only that one (FR-41). */
	sign: { id: SignId; word: string };
	/** Optional demo photo path from sign.media.photo for replay mode; omitted when no photo exists yet. */
	photoSrc?: string;
} & (
	| {
			replay?: false;
			/** The try that comes next (FR-44). */
			tries: Count;
			/** The one camera hint of three (FR-52). */
			hint: Hint;
			/** The FSL reviewer's tip for the sign; left out until the reviewer has written it, and then no tip row shows. */
			tip?: string;
			/** After the sixth miss no try is left: only "Skip for now" is drawn, no "Try again" and no tries count (FR-44). */
			only?: 'skip';
			/** The live camera picture, in memory only (FR-42): null with the stand-in checker, drawn as a plain box. Unset
			 * in the gallery samples: no picture. */
			stream?: MediaStream | null;
	  }
	| {
			/** After 3 misses: the demo plays again with the camera off, then 3 more tries (FR-44). */
			replay: true;
	  }
);

export type SignMissedEvents = {
	onClose: () => void;
	/** The next try; after the replay, Sign Check ready again. */
	onTryAgain: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
