// Tests only: never imported by app code. Runs the shared rule examples (shared/rules/index.json, NFR-52).
// Adapter contract: each registry entry takes an example's input and gives the shape of its expect, with the field
// names of its rule file. quiz-build: input holds the plan inputs and randoms, expect the items. sign-notes: input
// holds the notes and an event (expect the notes) or no event (expect the mistakes). engine: input.op picks the
// function; a run's input holds the plan or the saved run, the events and the best row, and its expect the resulting
// state, result, runResult, plan and best. engine compares only the keys its expect lists (see compared).
import { isDeepStrictEqual } from 'node:util';
import type { Rng } from './clock.ts';
import type { CameraEntry } from './content.ts';
import type { Numbers } from './numbers.ts';
import { assemblePlan, type Activity, type Plan } from './engine/plan.ts';
import { policyFor } from './engine/policy.ts';
import type { RunState, SavedRun } from './engine/state.ts';
import { advance, bestOf, latestRun, resumeRun, runResult, settleQuiz, startRun, type RunEvent } from './engine/step.ts';
import { applyNote, mistakeSet, type SignNote } from './notes.ts';
import { buildQuiz, type QuizInput, type QuizItem } from './quizBuild.ts';
import type { SignId } from './ids.ts';
import { lessonStatus } from './rules/lessonStatus.ts';
import { mergeBest, type Best } from './rules/merge.ts';
import { pointsFor } from './rules/points.ts';
import { gateOpen } from './rules/quizGate.ts';
import { starsFor } from './rules/stars.ts';
import type { Status } from './rules/lessonStatus.ts';
import { unlockedCard, unlockedStep, type Stop } from './unlock.ts';
import { courseStatusOf, percentOf } from './progress.ts';
import { nextStepOf } from './nextStep.ts';
import { challengeStatus, closeCall } from './challenge.ts';
import { finalQuestPassed } from './finalQuest.ts';
import { earnedBadges, type StopInfo } from './badges.ts';
import { triesAction } from './tries.ts';
import { practiceLessons, practiceSigns, type PracticeKind } from './practice.ts';
import type { CardId } from './ids.ts';

export type RuleIndex = {
	version: number;
	numbers: string;
	rules: readonly { id: string; file: string; fr: readonly string[]; apps: readonly string[] }[];
};
export type RuleFile = { rule: string; about: string; examples: readonly { name: string; input: unknown; expect: unknown }[] };
// eslint-disable-next-line @typescript-eslint/no-explicit-any -- each rule reads the input shape of its own example file
export type Registry = Record<string, (input: any, n: Numbers) => unknown>;

type Quiz = { correct: number; total: number };
const noBest: Best = { quiz: 0, stars: 0, points: 0, completed: false, quizPassed: false, signCheckPassed: false, passedAt: null };

/** Plays events the way the lesson holder does: next settles the quiz when settleQuiz takes it, then the merged best. */
export function playRun(p: Plan, s: RunState, events: readonly (RunEvent & { at: string })[], best: Best, n: Numbers) {
	for (const ev of events) {
		const settled = ev.t === 'next' ? settleQuiz(p, s, best, n, ev.at) : s;
		if (settled !== s) best = mergeBest(best, bestOf(p, settled, n));
		s = settled !== s ? settled : advance(p, s, ev, ev.at);
	}
	return { state: s, best };
}

/** engine.json's inputs: op picks the fields it reads. */
type EngineInput = {
	op: 'plan' | 'run' | 'policy' | 'latest';
	activity: Activity;
	id: string;
	intro: boolean;
	signs: SignId[];
	quizItems: QuizItem[];
	camera: SignId[];
	kinds?: Record<string, 'still-letter' | 'moving-letter' | 'word'>;
	randoms?: number[];
	maxCamera?: number;
	plan: Plan;
	saved?: SavedRun;
	now: string;
	events: (RunEvent & { at: string })[];
	best?: Best;
	runs: { planId: string; savedAt: string; plan: { activity: Activity } }[];
};

function engine(i: EngineInput, n: Numbers): unknown {
	if (i.op === 'plan')
		return {
			plan: assemblePlan({
				...i,
				camera: new Set(i.camera),
				kinds: i.kinds,
				maxCamera: i.maxCamera,
				rng: i.randoms ? replayRng(i.randoms) : undefined
			})
		};
	if (i.op === 'policy') return policyFor(i.activity, n);
	if (i.op === 'latest') return { planId: latestRun(i.runs)?.planId ?? null };
	const p: Plan = i.saved ? i.saved.plan : i.plan;
	const start = i.saved ? resumeRun(p, i.saved.state, i.now) : startRun(p, i.now);
	const { state, best } = playRun(p, start, i.events, i.best ?? noBest, n);
	const { completed, quizPassed, signCheckPassed } = bestOf(p, state, n);
	return { ...state, runResult: runResult(p, state, n), plan: p, best, bestFlags: { completed, quizPassed, signCheckPassed } };
}

/** Each rule id of index.json that the website runs, wrapped to give the shape of its examples' expect. */
export const registry: Registry = {
	stars: (i: Quiz, n) => ({ stars: starsFor(i.correct, i.total, n) }),
	'quiz-gate': (i: Quiz, n) => ({ open: gateOpen(i.correct, i.total, n) }),
	'lesson-status': (i: Parameters<typeof lessonStatus>[0]) => ({ status: lessonStatus(i) }),
	points: (i: Parameters<typeof pointsFor>[0], n) => ({ points: pointsFor(i, n) }),
	'best-merge': (i: { a: Best; b: Best }) => ({ best: mergeBest(i.a, i.b) }),
	'quiz-build': (i: QuizInput & { randoms: number[] }, n) => ({
		items: buildQuiz(i, n, replayRng(i.randoms)).map(({ kind, sign, options }) => ({ kind, sign, options }))
	}),
	'sign-notes': (i: { notes: SignNote[]; event?: { sign: string; ev: 'missed' | 'right' | 'first-try-pass'; at: string } }, n) => {
		if (!i.event) return { mistakes: mistakeSet(i.notes, n) };
		const { sign, ev, at } = i.event;
		const note = applyNote(
			i.notes.find((x) => x.sign === sign),
			sign,
			ev,
			at
		);
		const rest = i.notes.map((x) => (x.sign === sign ? note : x)).filter((x) => x !== undefined);
		return { notes: note && !i.notes.some((x) => x.sign === sign) ? [...rest, note] : rest };
	},
	engine,
	'engine-camera': engine,
	unlock: (i: { steps?: Stop[]; alphabetLessons?: string[]; best: Record<string, Best>; ask: string }, n) => {
		const best = new Map(Object.entries(i.best));
		return { open: i.steps ? unlockedStep(i.steps, best, i.ask) : unlockedCard(i.alphabetLessons ?? [], best, i.ask as CardId, n) };
	},
	percent: (i: { steps: Status[] }) => ({ percent: percentOf(i.steps) }),
	'course-status': (i: Parameters<typeof courseStatusOf>[0]) => ({ status: courseStatusOf(i) }),
	'next-step': (i: { steps: Parameters<typeof nextStepOf>[0] }) => {
		const next = nextStepOf(i.steps);
		return next ?? { id: null };
	},
	'challenge-status': (i: Parameters<typeof challengeStatus>[0]) => ({ status: challengeStatus(i) }),
	'close-call': (i: Quiz, n) => ({ close: closeCall(i.correct, i.total, n) }),
	'final-quest': (i: Quiz, n) => ({ passed: finalQuestPassed(i.correct, i.total, n) }),
	// Each best entry carries the kind and cameraSigns the stored row never holds: split into the Best and its info.
	badges: (i: { best: Record<string, Best & StopInfo>; notes: SignNote[]; finalsPassed: CardId[] }, n) => {
		const rows = Object.entries(i.best);
		return {
			earned: earnedBadges(
				{
					best: new Map(rows.map(([id, r]) => [id, { quiz: r.quiz, stars: r.stars, points: r.points, completed: r.completed, quizPassed: r.quizPassed, signCheckPassed: r.signCheckPassed, passedAt: r.passedAt }])),
					info: new Map(rows.map(([id, r]) => [id, { kind: r.kind, cameraSigns: r.cameraSigns }])),
					notes: i.notes,
					finalsPassed: i.finalsPassed
				},
				n
			)
		};
	},
	tries: (i: Parameters<typeof triesAction>[0], n) => ({ action: triesAction(i, n) }),
	'practice-sets': (
		i: { op: PracticeKind | 'replay'; notes: SignNote[]; lessons: Record<string, string[]>; unlockedLessons: string[]; best: Record<string, Best>; randoms: number[]; lesson?: string },
		n
	) => {
		const lessons = new Map(Object.entries(i.lessons));
		const best = new Map(Object.entries(i.best));
		if (i.op === 'replay') return { lessons: practiceLessons({ lessons, unlocked: i.unlockedLessons, best }), best: Object.fromEntries(best) };
		return { signs: practiceSigns({ kind: i.op, lesson: i.lesson, lessons, unlocked: i.unlockedLessons, notes: i.notes, n, rng: replayRng(i.randoms) }) };
	}
};

/** engine.json and engine-camera.json and practice-sets.json compare only the keys their expect lists (their about lines); every other rule
 * compares the whole answer. */
export function compared(id: string, got: unknown, expect: unknown): unknown {
	if ((id !== 'engine' && id !== 'engine-camera' && id !== 'practice-sets') || !got || typeof got !== 'object' || !expect || typeof expect !== 'object') return got;
	return Object.fromEntries(Object.keys(expect).map((k) => [k, (got as Record<string, unknown>)[k]]));
}

/** The examples' Rng (quiz-build.json about line): the listed numbers in order, from the first again when used up, each
 * modulo max; an empty list gives 0. */
export function replayRng(randoms: readonly number[]): Rng {
	let next = 0;
	return { int: (max) => (randoms.length === 0 ? 0 : randoms[next++ % randoms.length] % max) };
}

/** Empty camera list for tests that pin quiz-only flows regardless of camera-list.json (F-214). */
export const emptyCameraList: readonly CameraEntry[] = [];

/** Single-sign draft camera list for tests that exercise a one-sign camera step (F-214). */
export const oneSignCameraList = (sign: SignId): CameraEntry[] => [{ sign, state: 'draft' }];

/** Two-sign draft camera list for tests that exercise a two-sign Challenge camera row (F-214). */
export const twoSignCameraList: readonly CameraEntry[] = [
	{ sign: 'sign-a', state: 'draft' },
	{ sign: 'sign-b', state: 'draft' }
];

/** Runs every example of every rule listed for web. Gives the problems found; empty means pass. */
export function runExamples(index: RuleIndex, files: Readonly<Record<string, unknown>>, rules: Registry): string[] {
	const n = files[index.numbers] as Numbers;
	const problems: string[] = [];
	let ran = 0;
	for (const r of index.rules.filter((r) => r.apps.includes('web'))) {
		const file = files[r.file] as RuleFile;
		const fn = rules[r.id];
		if (file.rule !== r.id) problems.push(`${r.id}: ${r.file} says its rule is ${file.rule}`);
		else if (file.examples.length === 0) problems.push(`${r.id}: no examples`);
		else if (!fn) problems.push(`${r.id}: listed for web but has no function`);
		else
			for (const e of file.examples) {
				const got = compared(r.id, fn(e.input, n), e.expect);
				ran++;
				if (!isDeepStrictEqual(got, e.expect)) problems.push(`${r.id}: ${e.name}: gave ${JSON.stringify(got)}, expected ${JSON.stringify(e.expect)}`);
			}
	}
	if (ran === 0) problems.push('nothing ran');
	return problems;
}
