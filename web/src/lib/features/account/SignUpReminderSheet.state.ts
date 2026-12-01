export type SignUpReminderState = {
	/** The 3 moments a guest sees it, each once (FR-10): the first mastered lesson, a finished topic, before a Final Quest. */
	moment: 'lesson' | 'topic' | 'final';
};

export type SignUpReminderEvents = {
	onSignUp: () => void;
	/** "Not now", Esc, the back gesture or a tap outside: it closes with one tap. */
	onNotNow: () => void;
};
