/**
 * The confirm a teacher's row button opens before it changes what students see or a score (OS-2): Unpublish on a
 * published class lesson (SCR-79, FR-86), Excuse or Allow a redo on a "Skipped (camera)" exam item (SCR-88, SCR-89,
 * FR-100). Nothing changes until the teacher taps the action in this sheet.
 */
export type ConfirmState = {
	kind: 'unpublish' | 'excuse' | 'redo';
	/** The lesson's name, or the student's first and last name, as typed (FR-06, FR-20). */
	name: string;
	/** For an exam item: the item and its sign, as shown ("Alphabet Check 1 · item 5 · Sign Check: C"). */
	item?: string;
};

export type ConfirmEvents = {
	/** The safe choice: "Keep published" or "Keep as it is", Esc, the back gesture or a tap outside. */
	onKeep: () => void;
	/** "Unpublish", "Excuse" or "Allow a redo". */
	onConfirm: () => void;
};
