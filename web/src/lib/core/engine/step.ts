import { finalQuestPassed } from '#lib/core/finalQuest.ts';
import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { lessonStatus, type Status } from '#lib/core/rules/lessonStatus.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { pointsFor } from '#lib/core/rules/points.ts';
import { starsFor } from '#lib/core/rules/stars.ts';
import type { Activity, Plan } from '#lib/core/engine/plan.ts';
import { policyFor } from '#lib/core/engine/policy.ts';
import type { RunOutcome, RunState } from '#lib/core/engine/state.ts';

// The session engine (F-008; FR-26, FR-30, FR-31, FR-48, NFR-39, NFR-40), as shared/rules/engine.json says.
export type RunEvent = { t: 'next' } | { t: 'back' } | { t: 'answer'; right: boolean } | { t: 'skip' } | { t: 'not-passed' };

const isQuiz = (p: Plan, i: number) => ['watch-pick', 'match'].includes(p.steps[i]?.kind);
const firstQuiz = (p: Plan) => p.steps.findIndex((s) => s.kind === 'watch-pick' || s.kind === 'match');
const answered = (s: RunState, i: number) => s.answers.some((a) => a.step === i);
const quizAnswers = (p: Plan, s: RunState) => s.answers.filter((a) => isQuiz(p, a.step));
const passedSigns = (s: RunState, i: number): SignId[] => s.answers.filter((a) => a.step === i && a.right && a.sign !== undefined).map((a) => a.sign as SignId);

function itemOf(p: Plan, s: RunState, i: number): 'open' | 'passed' | 'skipped' | 'not-passed' {
	const step = p.steps[i];
	if (step?.kind !== 'camera') return 'open';
	const of = s.answers.filter((a) => a.step === i);
	if (of.some((a) => a.skipped)) return 'skipped';
	if (of.some((a) => a.notPassed)) return 'not-passed';
	const passed = passedSigns(s, i);
	return step.signs.every((sign) => passed.includes(sign)) ? 'passed' : 'open';
}

/** A camera item passed: every sign right (an answer with no sign stands for the step's first) and none skipped or not
 * passed (F-426). */
export function cameraItemPassed(p: Plan, s: RunState, i: number): boolean {
	const x = p.steps[i];
	if (x?.kind !== 'camera') return false;
	const of = s.answers.filter((a) => a.step === i);
	const right = of.filter((a) => a.right).map((a) => a.sign ?? x.signs[0]);
	return !of.some((a) => a.skipped || a.notPassed) && x.signs.every((sign) => right.includes(sign));
}
const finalCamPassed = (p: Plan, s: RunState) => p.steps.filter((_, i) => cameraItemPassed(p, s, i)).length;

const done = (p: Plan, s: RunState, i: number): boolean => (p.steps[i]?.kind === 'camera' ? itemOf(p, s, i) !== 'open' : answered(s, i));

function phaseAt(p: Plan, i: number): RunState['phase'] {
	const kind = p.steps[i]?.kind;
	if (kind === undefined) return 'done';
	return kind === 'camera' ? 'camera' : kind === 'note' || kind === 'sign' ? 'learn' : 'quiz';
}

/** Moving to a step clears its tries and matched pairs. */
const moveTo = (p: Plan, s: RunState, index: number, now: string): RunState => ({ ...s, index, phase: phaseAt(p, index), tries: 0, matched: 0, savedAt: now });

/** The quiz score as it stands: the right answers of the quiz steps, of all of them. */
function score(p: Plan, s: RunState, n: Numbers) {
	const total = p.steps.filter((_, i) => isQuiz(p, i)).length;
	const correct = quizAnswers(p, s).filter((a) => a.right).length;
	const pass = policyFor(p.activity, n).passPercent;
	// No pass mark (practice) or no quiz step (a camera-only run, F-268): never passed.
	return { correct, total, passes: pass !== null && total > 0 && correct * 100 >= pass * total };
}

export function startRun(p: Plan, now: string): RunState {
	return { v: 1, index: 0, phase: phaseAt(p, 0), answers: [], tries: 0, matched: 0, savedAt: now };
}

/**
 * A saved run picks up where it was, with the plan it was saved with. A saved state of another version, or one whose
 * step or phase does not fit the plan, starts over: the stored row is outside input.
 */
export function resumeRun(p: Plan, s: RunState, now: string): RunState {
	const fits =
		(s as RunState | null)?.v === 1 &&
		Number.isInteger(s.index) &&
		s.index >= 0 &&
		s.index <= p.steps.length &&
		(s.phase === phaseAt(p, s.index) || (s.phase === 'result' && s.index === p.gateAfter));
	return fits ? { ...s, savedAt: now } : startRun(p, now);
}

/**
 * One event. An event these rules do not name gives the state back unchanged. next on the gate step is settleQuiz's, as
 * it needs the best row: the holder calls settleQuiz first and advance when that gave the state back unchanged.
 */
export function advance(p: Plan, s: RunState, ev: RunEvent, now: string): RunState {
	const i = s.index;
	const step = p.steps[i];
	const failed = s.phase === 'result' && !s.result?.passed && p.activity !== 'final' && p.activity !== 'practice';
	if (ev.t === 'next') {
		if (s.phase === 'learn') return moveTo(p, s, i + 1, now);
		if (s.phase === 'result') {
			if (!failed) return moveTo(p, s, (p.gateAfter ?? i) + 1, now);
			return { ...moveTo(p, s, firstQuiz(p), now), answers: s.answers.filter((a) => !isQuiz(p, a.step)) }; // FR-30: the quiz alone again
		}
		if ((s.phase === 'quiz' || s.phase === 'camera') && done(p, s, i) && i !== p.gateAfter) return moveTo(p, s, i + 1, now);
		return s;
	}
	if (ev.t === 'back') {
		if ((s.phase === 'learn' || s.phase === 'quiz') && i > 0) return moveTo(p, s, i - 1, now);
		const firstSign = p.steps.findIndex((x) => x.kind === 'sign');
		if (failed && firstSign >= 0) return { ...moveTo(p, s, firstSign, now), answers: s.answers.filter((a) => !isQuiz(p, a.step)) };
		return s;
	}
	if ((s.phase !== 'quiz' && s.phase !== 'camera') || done(p, s, i)) return s;
	if (ev.t === 'skip') return step.kind === 'camera' ? moveTo(p, { ...s, answers: [...s.answers, { step: i, right: false, skipped: true }] }, i + 1, now) : s;
	if (ev.t === 'not-passed') return step.kind === 'camera' && p.activity === 'final' ? moveTo(p, { ...s, answers: [...s.answers, { step: i, right: false, notPassed: true }] }, i + 1, now) : s;
	if (ev.t !== 'answer') return s;
	const tries = s.tries + 1;
	if (step.kind === 'watch-pick') return { ...s, tries, answers: [...s.answers, { step: i, right: ev.right }], savedAt: now };
	if (step.kind === 'match') {
		const matched = s.matched + (ev.right ? 1 : 0);
		// FR-28: the board is right only when every pair was right the first time (S2 plan answer c).
		const done = matched === step.options.length ? [{ step: i, right: tries === matched }] : [];
		return { ...s, tries, matched, answers: [...s.answers, ...done], savedAt: now };
	}
	if (step.kind !== 'camera') return s;
	// A wrong camera answer counts one try; before advancing, the holder asks triesAction(misses = s.tries, canSee = true) what follows (FR-44, FR-51). A hand the camera cannot see sends no event, so it uses no try.
	if (ev.right) {
		const passed = passedSigns(s, i);
		const sign = step.signs.find((x) => !passed.includes(x));
		return sign ? { ...s, tries: 0, answers: [...s.answers, { step: i, right: true, sign }], savedAt: now } : s;
	}
	return { ...s, tries, savedAt: now };
}

/**
 * The quiz result, once per pass through the gate: on the answered gate step it stores what the run added (F-188) and
 * goes to the result; in any other state it gives s back unchanged, so a second call changes nothing. A retry keeps the
 * earlier result and the next settle adds to its points, so `before` must be the best as merged after the earlier
 * settle, never the best from before the run. The holder saves this state first, then merges bestOf.
 */
export function settleQuiz(p: Plan, s: RunState, before: Best | undefined, n: Numbers, now: string): RunState {
	if (s.phase !== 'quiz' || s.index !== p.gateAfter || !done(p, s, s.index)) return s;
	const settled: RunState = { ...s, phase: 'result', savedAt: now };
	const row = bestOf(p, settled, n);
	const added = Math.max(0, row.points - (before?.points ?? 0));
	const result = {
		stars: row.stars as RunOutcome['stars'],
		pointsAdded: (s.result?.pointsAdded ?? 0) + added,
		again: s.result ? s.result.again : (before?.completed ?? false),
		passed: row.quizPassed
	};
	return { ...settled, result };
}

/** FR-31, FR-56: the run's own best row at its quiz result; passedAt is the time of the settle. */
export function bestOf(p: Plan, s: RunState, n: Numbers): Best {
	const { correct, total, passes } = score(p, s, n);
	const items = p.steps.flatMap((x, i) => (x.kind === 'camera' ? [itemOf(p, s, i)] : []));
	const cameraItems = items.filter((x) => x === 'passed').length;
	if (p.activity === 'final' && items.length > 0) {
		// FR-37, FR-38, F-426: a camera item is one more item of the pass mark, so the row is worked out again after each.
		const camPassed = finalCamPassed(p, s);
		const ok = finalQuestPassed(correct + camPassed, total + items.length, n);
		return {
			quiz: correct,
			stars: starsFor(correct, total, n),
			points: pointsFor({ quizCorrect: correct, cameraItems: camPassed }, n),
			completed: ok,
			quizPassed: ok,
			signCheckPassed: camPassed === items.length,
			passedAt: ok ? s.savedAt : null
		};
	}
	return {
		quiz: correct,
		stars: starsFor(correct, total, n),
		points: pointsFor({ quizCorrect: correct, cameraItems }, n),
		completed: passes && items.every((x) => x !== 'open'),
		quizPassed: passes,
		signCheckPassed: items.length > 0 && items.every((x) => x === 'passed'),
		passedAt: passes ? s.savedAt : null
	};
}

/** FR-32, FR-48, FR-55: what the run shows. passed only once the quiz is settled; camera steps add their points. */
export function runResult(p: Plan, s: RunState, n: Numbers): { correct: number; total: number; stars: 0 | 1 | 2 | 3; passed: boolean; points: number; status: Status } {
	const { correct, total, passes } = score(p, s, n);
	const settled = s.phase === 'result' || s.phase === 'camera' || s.phase === 'done';
	const camera = p.steps.flatMap((x, i) => (x.kind === 'camera' ? [{ state: itemOf(p, s, i), signs: x.signs.length }] : []));
	const cameraRight = camera.filter((c) => c.state === 'passed').length;
	// F-426: a Final Quest passes as bestOf says, its camera items counted with its quiz.
	const passed = p.activity === 'final' && camera.length > 0 ? settled && finalQuestPassed(correct + finalCamPassed(p, s), total + camera.length, n) : passes && settled;
	return {
		correct,
		total,
		stars: starsFor(correct, total, n),
		passed,
		points: pointsFor({ quizCorrect: correct, cameraItems: cameraRight }, n),
		status: lessonStatus({
			locked: false,
			started: true,
			quizPassed: passed,
			completed: passed && camera.every((c) => c.state !== 'open'),
			signCheckPassed: camera.length > 0 && camera.every((c) => c.state === 'passed'),
			cameraSigns: camera.reduce((k, c) => k + c.signs, 0)
		})
	};
}

/** F-187: a practice set is never saved and never replaces a saved run. */
export function isSaved(activity: Activity): boolean {
	return activity !== 'practice';
}

/** F-187: Home's "Continue": the saved run with the newest savedAt (a tie: the first), never a practice set. */
export function latestRun<R extends { savedAt: string; plan: { activity: Activity } }>(runs: readonly R[]): R | undefined {
	return runs.filter((r) => isSaved(r.plan.activity)).reduce<R | undefined>((a, r) => (a === undefined || r.savedAt > a.savedAt ? r : a), undefined);
}
