import type { TextKey } from '#lib/data/text.svelte.ts';
import type { Status } from './main.ts';

/** The 4 public courses (FR-22). */
export type CourseId = 'alphabet' | 'everyday' | 'school' | 'health';

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
export type Backup = 'on-phone' | 'backed-up' | 'waiting';

export type HomeState = {
	/** The first visit shows the character and says where to begin. */
	firstVisit: boolean;
	/** The user's first name, logged in: "Welcome back, Ana". */
	name?: string;
	/** Shows the offline chip (SCR-40, FR-125). */
	offline: boolean;
	backup: Backup;
	/** The next step: its name, and Start or Continue. */
	next: { name: TextKey; started: boolean };
	/** In order. A locked course says what opens it (FR-23); `current` is the one the user is in. */
	courses: { id: CourseId; status: Status; current?: boolean }[];
};

export type HomeEvents = {
	/** The next step's game button. */
	onNext: () => void;
	/** A course card that is not locked: its quest map. */
	onOpenCourse: (id: CourseId) => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
