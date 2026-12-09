import type { Best } from '#lib/core/rules/merge.ts';

/** FR-134 (F-198, F-199): Sign Check later is offered for a lesson that is completed (its quiz passed), whose Sign Check
 * is not passed, and which has signs on the build's camera list. A lesson left at its camera step is not completed: its
 * own saved run resumes there, as a camera-only run never sets completed (F-268). */
export function signCheckLater(i: { best: Best | undefined; cameraSigns: number }): boolean {
	return i.best?.quizPassed === true && i.best.completed && !i.best.signCheckPassed && i.cameraSigns > 0;
}
