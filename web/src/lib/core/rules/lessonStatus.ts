export type Status = 'locked' | 'not-started' | 'in-progress' | 'completed' | 'mastered';

/**
 * FR-32, FR-48: the status a lesson shows. Mastered is worked out here, never stored. cameraSigns is how many of the
 * lesson's signs are on the build's camera list; locked comes from the unlock rule.
 */
export function lessonStatus(i: {
	locked: boolean;
	started: boolean;
	quizPassed: boolean;
	signCheckPassed: boolean;
	completed: boolean;
	cameraSigns: number;
}): Status {
	if (i.locked) return 'locked';
	if (i.completed && i.quizPassed && (i.signCheckPassed || i.cameraSigns === 0)) return 'mastered';
	if (i.completed) return 'completed';
	return i.started ? 'in-progress' : 'not-started';
}
