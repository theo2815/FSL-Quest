export type CheckNameState = {
	/** The name from Google, to confirm or change (FR-06). A sample value; the words of the app come from shared/text. */
	first: string;
	last: string;
	/** The guest progress is now in the account (FR-07, FR-126): the "Backed up" chip and its line. */
	backedUp: boolean;
	/** The user has already left the first-name field, so an empty name shows its error at once. */
	left: boolean;
};

export type CheckNameEvents = {
	/** Only with a first name. The last name may stay empty. */
	onSave: (name: { first: string; last: string }) => void;
};
