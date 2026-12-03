export type PrivacyNoticeState = {
	/** ready: the notice; offline: sign-up needs internet (FR-125); failed: the Google sign-in did not finish (NFR-33);
	 *  read: a signed-in user rereads it from the Privacy notice row, with only Back (AF-33b). */
	status: 'ready' | 'offline' | 'failed' | 'read';
};

export type PrivacyNoticeEvents = {
	onBack: () => void;
	/** "I agree, sign up with Google": the account is made only after this (FR-14). No Google code here. */
	onAgree: () => void;
	onNotNow: () => void;
	onTryAgain: () => void;
	/** Offline: keep learning as a guest. */
	onGuest: () => void;
};
