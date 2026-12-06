export type WelcomeState = {
	/** Offline: the guest way still works; log in says it needs internet (FR-125). */
	offline: boolean;
};

export type WelcomeEvents = {
	/** "Start learning": the guest way, the big button, no typing and no account (FR-01). */
	onStart: () => void;
	/** "Log in or sign up" (FR-03). Left out until accounts exist (S4): no button is drawn (audit answer 3). */
	onLogin?: () => void;
};
