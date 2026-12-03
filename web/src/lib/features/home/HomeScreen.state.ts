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
	/** The next step: its name, and Start or Continue; `fromClass`, the class it comes from, as typed (FR-20, SCR-52). */
	next: { name: TextKey; started: boolean; fromClass?: string };
	/** In order. A locked course says what opens it (FR-23); `current` is the one the user is in. */
	courses: { id: CourseId; status: Status; current?: boolean }[];
	/**
	 * Logged in with classes (SCR-52, FR-81): the classes the user joined, above the courses, with "Join a class".
	 * Each says its teacher, its work (the name as typed, FR-20, and a date as shown) and whether it is ready offline
	 * (FR-124). Left out: Home as SCR-09 draws it.
	 */
	classes?: {
		name: string;
		teacher: string;
		work: { title: string; status: 'not-started' | 'not-open'; date: string }[];
		ready: boolean;
	}[];
	/**
	 * Teacher mode on (SCR-71, FR-13, FR-71): the classes the user teaches, above the classes they joined. Each says its
	 * name as typed (FR-20), how many students, its next work that opens later (the name as typed, a date as shown), and
	 * its code (FR-73) and whether it is on (FR-75). Empty: "Create your first class". Left out: no teacher mode.
	 */
	teaching?: { name: string; students: number; code: string; codeOn: boolean; next?: { title: string; date: string } }[];
};

export type HomeEvents = {
	/** The next step's game button. */
	onNext: () => void;
	/** A course card that is not locked: its quest map. */
	onOpenCourse: (id: CourseId) => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
	/** A class card, by its place in `classes`: the class page (SCR-53). */
	onOpenClass?: (index: number) => void;
	/** SCR-50. */
	onJoinClass?: () => void;
	/** A class the user teaches, by its place in `teaching`: its class page (SCR-73). */
	onOpenTeachClass?: (index: number) => void;
	/** "Copy code" under a class the user teaches whose code is on, by its place in `teaching` (FR-73). */
	onCopyCode?: (index: number) => void;
	/** SCR-72. */
	onCreateClass?: () => void;
};
