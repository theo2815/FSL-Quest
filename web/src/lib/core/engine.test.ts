import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import type { Content, Lesson, Topic, Card } from './content.ts';
import type { Numbers } from './numbers.ts';
import type { Best } from './rules/merge.ts';
import { buildPlan, type Plan } from './engine/plan.ts';
import { bestOf, isSaved, resumeRun, runResult, settleQuiz, startRun } from './engine/step.ts';
import { applyNote, mistakeSet } from './notes.ts';
import { buildQuiz } from './quizBuild.ts';
import { playRun, replayRng } from './testkit.ts';

const n = JSON.parse(readFileSync(new URL('../../../../shared/rules/numbers.json', import.meta.url), 'utf-8')) as Numbers;
const at = (s: number) => `2026-12-05T09:00:${String(s).padStart(2, '0')}Z`;
const noBest: Best = { quiz: 0, stars: 0, points: 0, completed: false, quizPassed: false, signCheckPassed: false, passedAt: null };

const lesson: Lesson = { id: 'l1', topic: 't1', name: { en: '', fil: '', ceb: '' }, signs: ['a', 'b', 'c', 'd', 'e'], intro: { note: { en: '', fil: '', ceb: '' } } };
const topic: Topic = { id: 't1', card: 'alphabet', name: { en: '', fil: '', ceb: '' }, lessons: ['l1'], challenge: { id: 'ch1' } };
const card: Card = { id: 'alphabet', name: { en: '', fil: '', ceb: '' }, covers: { en: '', fil: '', ceb: '' }, topics: ['t1'], finalQuest: { id: 'fq1' } };
const content: Content = { version: 1, signs: new Map(), lessons: new Map([['l1', lesson]]), topics: new Map([['t1', topic]]), cards: new Map([['alphabet', card]]), camera: [] };
const plan = (camera: string[] = []) => buildPlan({ activity: 'lesson', id: 'l1', c: content, n, camera: new Set(camera), rng: replayRng([3, 1, 4, 1, 5, 9, 2, 6]) });

/** Plays the run to the quiz result with the first `right` quiz questions answered right and the rest wrong. */
function toResult(p: Plan, right: number, best = noBest) {
	const quiz = p.steps.flatMap((s, i) => (s.kind === 'watch-pick' || s.kind === 'match' ? [{ i, s }] : []));
	const events: Parameters<typeof playRun>[2][number][] = [];
	let t = 0;
	for (let i = 0; i < quiz[0].i; i++) events.push({ t: 'next', at: at(t++) });
	quiz.forEach(({ s }, q) => {
		const pairs = s.kind === 'match' ? s.options.length : 1;
		if (q >= right) events.push({ t: 'answer', right: false, at: at(t++) });
		for (let k = 0; k < pairs; k++) events.push({ t: 'answer', right: true, at: at(t++) });
		events.push({ t: 'next', at: at(t++) });
	});
	return playRun(p, startRun(p, at(0)), events, best, n);
}

describe('engine', () => {
	it('engine: the plan of a lesson with no camera signs has no camera step', () => {
		const p = plan();
		expect(p.steps.some((s) => s.kind === 'camera')).toBe(false);
		expect(p.gateAfter).toBe(p.steps.length - 1);
		expect(plan(['b']).steps.at(-1)).toEqual({ kind: 'camera', signs: ['b'] });
	});

	it('engine: a failed gate returns to the first quiz step and keeps the Learn steps', () => {
		const p = plan();
		const failed = toResult(p, 2).state;
		expect(failed.phase).toBe('result');
		const { state } = playRun(p, failed, [{ t: 'next', at: at(59) }], noBest, n);
		expect(state).toMatchObject({ index: 6, phase: 'quiz', answers: [], tries: 0 });
		expect(p.steps.slice(0, 6).map((s) => s.kind)).toEqual(['note', 'sign', 'sign', 'sign', 'sign', 'sign']);
	});

	it('engine: back at a failed gate returns to the first sign step', () => {
		const p = plan();
		const { state } = playRun(p, toResult(p, 2).state, [{ t: 'back', at: at(59) }], noBest, n);
		expect(state).toMatchObject({ index: 1, phase: 'learn', answers: [] });
	});

	it('engine: resume keeps the answers and sets savedAt', () => {
		const p = plan();
		const saved = { ...toResult(p, 5).state, index: 9, phase: 'quiz' as const };
		const back = resumeRun(p, saved, '2026-12-06T18:30:00Z');
		expect(back).toEqual({ ...saved, savedAt: '2026-12-06T18:30:00Z' });
		// A saved row is outside input: a step past the plan or a phase that is not its step's starts over.
		expect(resumeRun(p, { ...saved, index: 99 }, at(9))).toEqual(startRun(p, at(9)));
		expect(resumeRun(p, { ...saved, index: 1 }, at(9))).toEqual(startRun(p, at(9)));
	});

	it('engine: settleQuiz twice gives the same state', () => {
		const p = plan();
		const quiz = toResult(p, 5);
		const atGate = { ...quiz.state, phase: 'quiz' as const };
		delete atGate.result;
		const once = settleQuiz(p, atGate, noBest, n, at(59));
		expect(once.result).toEqual({ stars: 3, pointsAdded: 50, again: false, passed: true });
		expect(settleQuiz(p, once, quiz.best, n, at(59))).toBe(once);
	});

	it('engine: pointsAdded is never below 0 on a replay', () => {
		const before: Best = { quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: at(1) };
		const { state, best } = toResult(plan(), 3, before);
		expect(state.result).toEqual({ stars: 1, pointsAdded: 0, again: true, passed: true });
		expect(best).toEqual(before);
	});

	it('buildPlan practice uses the given signs and keeps their order', () => {
		const p = buildPlan({ activity: 'practice', id: 'mistakes', c: content, n, camera: new Set(), rng: replayRng([3, 1, 4]), signs: ['d', 'a', 'gone', 'c'] });
		// One question per sign the content has, in the order given; a sign it no longer has is left out (rule 7).
		expect(p.steps.map((s) => s.kind === 'watch-pick' && s.sign)).toEqual(['d', 'a', 'c']);
		expect(p).toMatchObject({ id: 'mistakes', activity: 'practice', gateAfter: 2 });
		expect(p.steps.every((s) => s.kind === 'watch-pick' && s.options.includes(s.sign) && s.options.length === n.quizBuild.watchPickOptions)).toBe(true);
	});

	it('engine: isSaved is true for lesson, challenge and final and false for practice', () => {
		expect([isSaved('lesson'), isSaved('challenge'), isSaved('final'), isSaved('practice')]).toEqual([true, true, true, false]);
		const practice = { ...plan(), activity: 'practice' as const };
		expect(bestOf(practice, toResult(practice, 0).state, n)).toMatchObject({ quizPassed: false, completed: false });
	});

	const finalCamera: Plan = {
		id: 'fq-1',
		activity: 'final',
		steps: [
			{ kind: 'camera', signs: ['sign-a'] },
			{ kind: 'camera', signs: ['sign-b'] }
		]
	};
	const lessonCamera: Plan = {
		id: 'l-1',
		activity: 'lesson',
		steps: [
			{ kind: 'camera', signs: ['sign-a'] },
			{ kind: 'camera', signs: ['sign-b'] }
		]
	};

	it('engine: FR-44 a Final Quest camera item ends not passed after 3 misses and the run moves on', () => {
		const events = [
			{ t: 'answer' as const, right: false, at: at(1) },
			{ t: 'answer' as const, right: false, at: at(2) },
			{ t: 'answer' as const, right: false, at: at(3) },
			{ t: 'not-passed' as const, at: at(4) }
		];
		const { state } = playRun(finalCamera, startRun(finalCamera, at(0)), events, noBest, n);
		expect(state).toMatchObject({ index: 1, phase: 'camera', tries: 0, answers: [{ step: 0, right: false, notPassed: true }] });
	});

	it('engine: a not-passed event on a lesson camera step changes nothing', () => {
		const start = startRun(lessonCamera, at(0));
		const { state } = playRun(lessonCamera, start, [{ t: 'not-passed', at: at(1) }], noBest, n);
		expect(state).toEqual(start);
		expect(state).toMatchObject({ index: 0, answers: [] });
	});

	it('engine: a not-passed event on a quiz step of a Final Quest changes nothing', () => {
		const quizThenCamera: Plan = {
			id: 'fq-2',
			activity: 'final',
			steps: [
				{ id: 'q1', kind: 'watch-pick', sign: 'sign-a', options: ['sign-a', 'sign-b', 'sign-c'] },
				{ kind: 'camera', signs: ['sign-a'] }
			],
			gateAfter: 0
		};
		const start = startRun(quizThenCamera, at(0));
		const { state } = playRun(quizThenCamera, start, [{ t: 'not-passed', at: at(1) }], noBest, n);
		expect(state).toEqual(start);
	});

	it('engine: a wrong camera answer adds one try and records no answer; six of them keep the step open', () => {
		const one = playRun(lessonCamera, startRun(lessonCamera, at(0)), [{ t: 'answer', right: false, at: at(1) }], noBest, n).state;
		expect(one).toMatchObject({ index: 0, tries: 1, answers: [] });
		const sixEvents = Array.from({ length: 6 }, (_, k) => ({ t: 'answer' as const, right: false, at: at(k + 1) }));
		const six = playRun(lessonCamera, startRun(lessonCamera, at(0)), sixEvents, noBest, n).state;
		expect(six).toMatchObject({ index: 0, tries: 6, answers: [] });
	});
});

describe('notes', () => {
	it('notes: a missed sign joins and a right answer removes it', () => {
		const missed = applyNote(undefined, 'a', 'missed', at(1));
		expect(missed).toEqual({ sign: 'a', missed: true, missedAt: at(1), firstTryPass: false });
		expect(mistakeSet([missed!], n)).toEqual(['a']);
		const right = applyNote(missed, 'a', 'right', at(2));
		expect(mistakeSet([right!], n)).toEqual([]);
	});
});

describe('FR-28 FR-128 quizBuild', () => {
	it('quizBuild: a lesson of 3 signs still builds the whole quiz', () => {
		const items = buildQuiz({ activity: 'quick', lesson: ['a', 'b', 'c'], topic: ['a', 'b', 'c'], card: ['a', 'b', 'c', 'd'] }, n, replayRng([2, 0, 1]));
		expect(items).toHaveLength(n.quizSize.quick);
		expect(new Set(items.map((x) => x.sign))).toEqual(new Set(['a', 'b', 'c']));
	});

	it('quizBuild: a match board counts as one question', () => {
		const p = plan();
		const matches = p.steps.filter((s) => s.kind === 'match');
		expect(matches).toHaveLength(1);
		expect(matches[0].kind === 'match' && matches[0].options).toHaveLength(n.quizBuild.matchPairs);
		expect(runResult(p, toResult(p, 5).state, n)).toMatchObject({ correct: n.quizSize.quick, total: n.quizSize.quick });
	});
});
