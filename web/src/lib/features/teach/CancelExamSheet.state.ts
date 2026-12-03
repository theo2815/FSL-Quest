export type CancelExamState = {
	/** The exam's name, as typed (FR-20). */
	title: string;
	/** Offline: cancelling changes the server, so "Cancel exam" is off and says why (FR-125). */
	offline: boolean;
	/** The students it affects, when known (online): handed in, and taking it now (audit L1096). */
	counts?: { done: number; now: number };
};

export type CancelExamEvents = {
	/** "Keep exam", Esc, the back gesture or a tap outside: the safe choice. */
	onKeep: () => void;
	/** "Cancel exam": no student can start it; results already handed in are kept (FR-130). Off while offline. */
	onCancelExam: () => void;
};
