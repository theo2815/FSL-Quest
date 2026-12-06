import type { CardId } from '#lib/core/ids.ts';

/** The 6 badges (FR-58). */
export type BadgeId = 'first' | 'alpha' | 'perfect' | 'camera' | 'health' | 'quest';

export type ProgressState = {
	/** Shows the offline chip (SCR-40, FR-125). */
	offline: boolean;
	/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
	backup: 'on-phone' | 'backed-up' | 'waiting';
	/** The next step beside the progress, as Home's (F-069). Left out: all four courses are done (F-067). */
	next?: { id: string; name: string; started: boolean; fromClass?: string };
	/** The same numbers as the quest maps (FR-65). Left out, nothing is done yet: the empty state. */
	done?: {
		stars: { n: number; total: number };
		/** From the best tries only. */
		points: number;
		badges: { n: number; total: number };
		/** `percent` is how much of the course is done, never a score for a sign (FR-65, FR-52). */
		courses: { id: CardId; percent: number; status: 'not-started' | 'in-progress' | 'completed' }[];
		badgeList: { id: BadgeId; earned: boolean }[];
	};
};

export type ProgressEvents = {
	/** A course card: its quest map. */
	onOpenCourse: (id: CardId) => void;
	/** "See my certificate" on a finished course: its certificate (SCR-32), or for a guest the sign-up step (SCR-33). */
	onCertificate: (id: CardId) => void;
	/** The next step's game button; the empty state's Start. */
	onNext: () => void;
	onHome: () => void;
	onPractice: () => void;
	onSettings: () => void;
};
