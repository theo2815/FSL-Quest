export type LogOutState = {
	/** Results not backed up yet (FR-09, FR-126). Above 0 the warning comes first: wait for internet is the main button. */
	waiting: number;
};

export type LogOutEvents = {
	/** Log out: this phone then keeps no account or class data (FR-09). With results waiting, they are lost. */
	onLogOut: () => void;
	/** Cancel, or "Wait for internet"; also Esc, the back gesture or a tap outside. */
	onStay: () => void;
};
