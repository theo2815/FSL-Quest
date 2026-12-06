import type { CourseId, WorkStatus } from './main.ts';

/** A piece of class work (FR-81): its kind, name, date and state. */
export type ClassWork = {
	status: WorkStatus;
	/** The due date, the open time of an exam, or the day it was done, as it is shown.
	 * A sample value until S5: the class screens' state holders fill it with dateTimeWords. */
	date: string;
} & (
	| { kind: 'lesson' | 'exam'; /** As the teacher typed it (FR-20). */ title: string }
	| { kind: 'assigned'; course: CourseId; lesson: number }
);

export type ClassPageState = {
	/** The class name as typed (FR-20). */
	className: string;
	teacher: string;
	offline: boolean;
	/** The class work is on this device (FR-124). Not yet: each item needs internet once and cannot open. */
	downloaded: boolean;
	/** The teacher left the leaderboard on (FR-107): its link shows. */
	leaderboard: boolean;
	/** Empty: nothing published yet. */
	work: ClassWork[];
};

export type ClassPageEvents = {
	onBack: () => void;
	/** A piece of work, by its place in `work`: a class lesson or an assigned lesson (SCR-54), an exam (SCR-55). */
	onOpenWork: (index: number) => void;
	onLeaderboard: () => void;
	onResults: () => void;
	/** The SCR-63 confirm (FR-80). Needs internet. */
	onLeave: () => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
