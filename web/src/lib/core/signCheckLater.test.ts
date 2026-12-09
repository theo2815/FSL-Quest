import { expect, it } from 'vitest';
import type { Best } from './rules/merge.ts';
import { lessonStatus } from './rules/lessonStatus.ts';
import { signCheckLater } from './signCheckLater.ts';

// FR-134 (F-198, F-199): Sign Check later is offered for a lesson whose quiz is passed and whose Sign Check is not.
const row = (over: Partial<Best> = {}): Best => ({
	quiz: 5,
	stars: 3,
	points: 50,
	completed: true,
	quizPassed: true,
	signCheckPassed: false,
	passedAt: '2026-12-05T09:00:00Z',
	...over
});

it('signCheckLater: FR-134 offered when the quiz is passed, Sign Check is not and the lesson has camera signs', () => {
	expect(signCheckLater({ best: row(), cameraSigns: 1 })).toBe(true);
});

it('signCheckLater: not offered with no best row, a quiz not passed, a Sign Check passed or no camera sign', () => {
	// Quiz passed but left at its camera step: the lesson's own saved run resumes there, and a camera-only pass could never
	// complete it (F-268).
	expect(signCheckLater({ best: row({ completed: false }), cameraSigns: 3 })).toBe(false);
	expect(signCheckLater({ best: undefined, cameraSigns: 3 })).toBe(false);
	expect(
		signCheckLater({
			best: row({ quizPassed: false, completed: false }),
			cameraSigns: 3
		})
	).toBe(false);
	expect(signCheckLater({ best: row({ signCheckPassed: true }), cameraSigns: 3 })).toBe(false);
	expect(signCheckLater({ best: row(), cameraSigns: 0 })).toBe(false);
});

it('signCheckLater: FR-134 a lesson passed by quiz alone reads completed with camera signs and mastered after the camera pass', () => {
	const i = {
		locked: false,
		started: true,
		quizPassed: true,
		completed: true,
		signCheckPassed: false,
		cameraSigns: 3
	};
	expect(lessonStatus(i)).toBe('completed');
	expect(lessonStatus({ ...i, signCheckPassed: true })).toBe('mastered');
});
