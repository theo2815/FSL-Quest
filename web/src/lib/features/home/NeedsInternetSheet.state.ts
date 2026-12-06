/** SCR-40 shows one thing: an action that needs internet, tried offline, says so instead of failing (FR-125). The
 *  title names what needs it: logging in (S4), a lesson not yet on this device, or saving the app (S2-29b). */
export type NeedsInternetState = { what: 'login' | 'lesson' | 'install' };

export type NeedsInternetEvents = {
	/** "OK, got it", Esc, the back gesture or a tap outside. */
	onOk: () => void;
};
