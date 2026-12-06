import type { TextKey } from '#lib/data/text.svelte.ts';

export type CertificateNeedsAccountState = {
	/** The top bar's title: the Final Quest that was passed. */
	title: TextKey;
	/** Offline: sign-up needs the internet, so its button is off until the device is online (FR-125). */
	offline?: boolean;
};

export type CertificateNeedsAccountEvents = {
	onClose: () => void;
	/** "Sign up with Google": the privacy notice (SCR-03); the certificate follows with no redo (FR-63). */
	/** Left out until accounts exist (S4): no line asks for an account, and "Not now" is the one main button (audit answer 3; s2-19-fix). */
	onSignUp?: () => void;
	/** "Not now": the pass stays on this phone. */
	onNotNow: () => void;
};
