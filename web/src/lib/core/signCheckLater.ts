import type { Best } from '#lib/core/rules/merge.ts';

/** FR-134 (F-198, F-199): Sign Check later is offered for a lesson whose quiz is passed, whose Sign Check is not, and
 * which has signs on the build's camera list. */
export function signCheckLater(i: { best: Best | undefined; cameraSigns: number }): boolean {
	return i.best?.quizPassed === true && i.best.signCheckPassed === false && i.cameraSigns > 0;
}
