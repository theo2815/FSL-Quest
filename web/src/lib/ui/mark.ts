/** A state said in a line: an icon and words (NFR-26). `InlineStatus` draws it; a card, a row or a cell hands it in. */
export type Mark = {
	icon: string;
	text: string;
	/** The colour: plain, right, miss (warm, never alarm red), locked or offline. */
	tone?: 'plain' | 'right' | 'miss' | 'locked' | 'offline';
	/** The state's name for the checks (data-status), such as "needs-internet". Defaults to the tone. */
	status?: string;
	/** Body weight, for a lesser state beside a more urgent bold one, such as what opens later beside what is due. */
	quiet?: boolean;
};
