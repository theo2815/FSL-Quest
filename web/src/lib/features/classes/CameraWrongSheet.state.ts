import type { TextKey } from '#lib/data/text.svelte.ts';

/** SCR-60: what a "Report a camera miss" flag sends, and whether it is saved (FR-110). */
export type CameraWrongState = {
	/** The sign the camera checked. */
	sign: TextKey;
	/** The class work's title as typed (FR-20). */
	work: string;
	/** The item's number in that work. */
	item: number;
	/** The flag is saved and waits for internet. Before that, the student is asked. */
	saved: boolean;
};

export type CameraWrongEvents = {
	/** "Send report": saved now, sent when online. */
	onSend: () => void;
	/** Cancel, "OK, got it", Esc, the back gesture or a tap outside. */
	onClose: () => void;
};
