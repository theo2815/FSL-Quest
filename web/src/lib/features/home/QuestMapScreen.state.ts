import type { CardId } from '#lib/core/ids.ts';
import type { Status } from './main.ts';
import type { Backup, HomeEvents, Next } from './HomeScreen.state.ts';

export type QuestMapState = {
	course: CardId;
	/** The first visit shows the character beside the next step and says where to start. */
	firstVisit: boolean;
	offline: boolean;
	backup: Backup;
	/** The next step in this course. Left out: every step here is done, and the map says so (F-067). */
	next?: Next;
	/** Lessons, Challenges and the Final Quest, in order (FR-24, FR-25). */
	stops: {
		id: string;
		name: string;
		kind: 'lesson' | 'challenge' | 'final';
		status: Status;
		/** Your next stop. */
		next?: boolean;
		/** On a locked stop: what opens it. */
		opens?: string;
		/** Not on this phone yet: "Needs internet once". */
		needsInternet?: boolean;
		/** On a lesson whose quiz is passed and whose Sign Check is not: "Do Sign Check" is offered under the map (FR-134). */
		signCheck?: true;
	}[];
	/** "Pause motion" was pressed (S3): the water and the palms stand still. Left out: false. The app hands in
	 *  `paused()` of `#lib/data/motion.svelte.ts`, which starts still on a device set to reduce motion. */
	paused?: boolean;
};

export type QuestMapEvents = {
	onBack: () => void;
	/** The next step's game button. */
	onNext: () => void;
	/** A stop that is not locked. */
	onOpenStop: (id: string) => void;
	/** "Do Sign Check" on a lesson that has it offered (FR-134). */
	onSignCheckLater: (id: string) => void;
	/** The "Pause motion" / "Play motion" button (S3); the app calls `setPaused` of the motion setting. */
	onTogglePause?: () => void;
} & Pick<HomeEvents, 'onPractice' | 'onProgress' | 'onSettings'>;
