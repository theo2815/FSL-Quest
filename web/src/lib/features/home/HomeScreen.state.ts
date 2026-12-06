import type { CardId } from '#lib/core/ids.ts';
import type { Status } from './main.ts';

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
export type Backup = 'on-phone' | 'backed-up' | 'waiting';

/** The next step on Home and a quest map (F-069): its ID, its name in the text language, Start or Continue, and
 *  `fromClass`, the class it comes from, as typed (FR-20, SCR-52). */
export type Next = { id: string; name: string; started: boolean; fromClass?: string };

export type HomeState = {
	/** The first visit shows the character and says where to begin. */
	firstVisit: boolean;
	/** The user's first name, logged in: "Welcome back, Ana". */
	name?: string;
	/** Shows the offline chip (SCR-40, FR-125). */
	offline: boolean;
	backup: Backup;
	/** The next step. Left out: nothing is left to do, and Home says so (F-067). */
	next?: Next;
	/** In order. A locked course says what opens it (FR-23); `current` is the one the user is in. */
	courses: { id: CardId; status: Status; current?: boolean }[];
	/**
	 * Logged in with classes (SCR-52, FR-81): the classes the user joined, above the courses, with "Join a class".
	 * Each says its teacher, its work (the name as typed, FR-20, and a date as shown) and whether it is ready offline
	 * (FR-124). Left out: Home as SCR-09 draws it.
	 */
	classes?: {
		id: string;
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
	teaching?: { id: string; name: string; students: number; code: string; codeOn: boolean; next?: { title: string; date: string } }[];
};

export type HomeEvents = {
	/** The next step's game button. */
	onNext: () => void;
	/** A course card that is not locked: its quest map. */
	onOpenCourse: (id: CardId) => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
	/** A class card, by its ID: the class page (SCR-53). */
	onOpenClass?: (id: string) => void;
	/** SCR-50. */
	onJoinClass?: () => void;
	/** A class the user teaches, by its ID: its class page (SCR-73). */
	onOpenTeachClass?: (id: string) => void;
	/** "Copy code" under a class the user teaches whose code is on, by its ID (FR-73). */
	onCopyCode?: (id: string) => void;
	/** SCR-72. */
	onCreateClass?: () => void;
};
