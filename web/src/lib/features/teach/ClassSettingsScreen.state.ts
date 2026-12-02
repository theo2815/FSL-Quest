export type ClassSettingsState = {
	/** The class name, as typed (FR-20). */
	className: string;
	/** The class leaderboard is on; it starts on (FR-107). Off, it is hidden for every student in the class. */
	leaderboard: boolean;
};

export type ClassSettingsEvents = {
	onBack: () => void;
	/** The leaderboard switch (FR-107). */
	onLeaderboard: (on: boolean) => void;
	/** "Open leaderboard": the teacher sees the students' leaderboard (SCR-59, FR-106). Shown while it is on. */
	onOpenLeaderboard: () => void;
	/** "Code tools" (SCR-74). */
	onCodeTools: () => void;
	/** The class's other sections. */
	onWork: () => void;
	onStudents: () => void;
	onResults: () => void;
	/** The main tabs. */
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
