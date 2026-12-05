import type { Numbers } from '#lib/core/numbers.ts';
import type { Activity } from '#lib/core/engine/plan.ts';

/** What an activity allows and where its result goes (design § 4). */
export type Policy = {
	tries: number;
	demoReplay: boolean;
	moreTries: number;
	saved: boolean;
	skip: 'completes' | 'not-passed' | 'skipped-camera';
	passPercent: number | null;
	timerSeconds: number | null;
	result: 'none' | 'own' | 'class' | 'both';
};

/** FR-37, FR-38, FR-44, F-187: a lesson and a Challenge 3 tries, a demo replay, 3 more; a Final Quest 3 tries, then not passed. */
export function policyFor(activity: Activity, n: Numbers): Policy {
	const lesson: Policy = {
		tries: n.tries.base,
		demoReplay: n.tries.demoReplay,
		moreTries: n.tries.more,
		saved: true,
		skip: 'completes',
		passPercent: n.quizGate,
		timerSeconds: null,
		result: 'own'
	};
	if (activity === 'final') return { ...lesson, demoReplay: false, moreTries: 0, skip: 'not-passed', passPercent: n.finalQuestPass };
	if (activity === 'practice') return { ...lesson, saved: false, passPercent: null, result: 'none' };
	// shortcut: an exam and a redo take the teacher's settings (FR-91 to FR-104); only their skip and result are set, until S4.
	if (activity === 'exam' || activity === 'redo') return { ...lesson, skip: 'skipped-camera', passPercent: null, result: 'class' };
	return lesson;
}
