import type { Numbers } from '#lib/core/numbers.ts';

/** FR-55: the points of one run. cameraItems is the number of camera items passed. */
export function pointsFor(i: { quizCorrect: number; cameraItems: number }, n: Numbers): number {
	return i.quizCorrect * n.points.quizAnswer + i.cameraItems * n.points.cameraItem;
}
