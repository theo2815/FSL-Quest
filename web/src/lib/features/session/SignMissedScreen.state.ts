import type { TextKey } from '#lib/data/text.svelte.ts';
import type { SignId } from '#lib/core/ids.ts';
import type { Count, Header } from './main.ts';

export type SignMissedState = {
	header: Header;
	count: Count;
	/** The sign that was asked for, and only that one (FR-41). */
	sign: { id: SignId; word: string };
} & (
	| {
			replay?: false;
			/** The try that comes next (FR-44). */
			tries: Count;
			/** The one camera hint the sign check picked, such as "Sign a little slower." (FR-52). */
			hint: TextKey;
			/** The FSL reviewer's tip for the sign; left out until the reviewer has written it, and then no tip row shows. */
			tip?: string;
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
