/** The best result of one lesson, Challenge or Final Quest. passedAt is the ISO time of the first pass, or null. */
export type Best = {
	quiz: number;
	stars: number;
	points: number;
	completed: boolean;
	quizPassed: boolean;
	signCheckPassed: boolean;
	passedAt: string | null;
};

/** FR-31, FR-56, NFR-39: field by field, so any order and any repeat give the same best. */
export function mergeBest(a: Best, b: Best): Best {
	return {
		quiz: Math.max(a.quiz, b.quiz),
		stars: Math.max(a.stars, b.stars),
		points: Math.max(a.points, b.points),
		completed: a.completed || b.completed,
		quizPassed: a.quizPassed || b.quizPassed,
		signCheckPassed: a.signCheckPassed || b.signCheckPassed,
		// shortcut: string order is time order only for UTC instants written alike (this device's Clock); compare
		// as times when rows from another device merge in (FR-123, S5).
		passedAt: a.passedAt === null ? b.passedAt : b.passedAt === null || a.passedAt < b.passedAt ? a.passedAt : b.passedAt
	};
}
