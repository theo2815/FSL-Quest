/** One student on the board (FR-105). */
export type BoardRow = {
	/** First name and last initial only, "Maria S.": never the full name (FR-105). */
	name: string;
	/** Class points, from class work only (FR-105, FR-56). */
	points: number;
	/** This is the student who is looking. */
	you?: boolean;
};

export type LeaderboardState = {
	/** The class name as typed (FR-20). */
	className: string;
	/** Highest first: the rank is the row's place in the list. Empty: no points yet. */
	board: BoardRow[];
};

export type LeaderboardEvents = {
	onBack: () => void;
	onWork: () => void;
	onResults: () => void;
	onPractice: () => void;
	onProgress: () => void;
	onSettings: () => void;
};
