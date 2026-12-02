import type { WorkResult } from './main.ts';

export type MyResultsState = {
	/** The class name as typed (FR-20). */
	className: string;
	/** The teacher left the leaderboard on (FR-107): its link shows. */
	leaderboard: boolean;
	/** The student's class work, the same as the teacher sees of this student (FR-113). Empty: nothing done yet. */
	results: WorkResult[];
};

export type MyResultsEvents = {
	onBack: () => void;
	onWork: () => void;
	onLeaderboard: () => void;
	/** "Redo item" on an item the teacher allowed again (SCR-62, FR-100): the work's place in `results`, the item's
	 * number. */
	onRedo: (work: number, item: number) => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
