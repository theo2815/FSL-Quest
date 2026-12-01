import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Status } from './main.ts';
import type { Backup, CourseId, HomeEvents } from './HomeScreen.state.ts';

export type QuestMapState = {
	course: CourseId;
	/** The first visit shows the character beside the next step and says where to start. */
	firstVisit: boolean;
	offline: boolean;
	backup: Backup;
	/** The next step: its name, and Start or Continue. */
	next: { name: TextKey; started: boolean };
	/** Lessons, Challenges and the Final Quest, in order (FR-24, FR-25). */
	stops: {
		id: string;
		name: TextKey;
		status: Status;
		/** Your next stop. */
		next?: boolean;
		/** On a locked stop: what opens it. */
		opens?: TextKey;
		/** Not on this phone yet: "Needs internet once". */
		needsInternet?: boolean;
	}[];
};

export type QuestMapEvents = {
	onBack: () => void;
	/** The next step's game button. */
	onNext: () => void;
	/** A stop that is not locked. */
	onOpenStop: (id: string) => void;
} & Pick<HomeEvents, 'onPractice' | 'onProgress' | 'onSettings'>;
