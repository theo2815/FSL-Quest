import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import type { Content, Lesson, Sign, Topic, Card } from './content.ts';
import type { Numbers } from './numbers.ts';
import type { Best } from './rules/merge.ts';
import { assemblePlan, buildPlan, type Plan } from './engine/plan.ts';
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

	const row: Plan = {
		id: 'ch-1',
		activity: 'challenge',
		steps: [{ kind: 'camera', signs: ['sign-a', 'sign-b', 'sign-c'] }]
	};
	const qc: Plan = {
		id: 'l-1',
		activity: 'lesson',
		gateAfter: 0,
		steps: [
			{ id: 'q1', kind: 'watch-pick', sign: 'sign-a', options: ['sign-a', 'sign-b', 'sign-c'] },
			{ kind: 'camera', signs: ['sign-a'] }
		]
	};
	const toCamera = [
		{ t: 'answer' as const, right: true, at: at(1) },
		{ t: 'next' as const, at: at(2) },
		{ t: 'next' as const, at: at(3) }
	];

	it('engine: a camera row asks its signs in order and a right answer moves to the next sign with 0 tries', () => {
		const events = [
			{ t: 'answer' as const, right: true, at: at(1) },
			{ t: 'answer' as const, right: false, at: at(2) },
			{ t: 'answer' as const, right: false, at: at(3) },
			{ t: 'answer' as const, right: true, at: at(4) }
		];
		const { state } = playRun(row, startRun(row, at(0)), events, noBest, n);
		expect(state).toMatchObject({
			index: 0,
			tries: 0,
			answers: [
				{ step: 0, right: true, sign: 'sign-a' },
				{ step: 0, right: true, sign: 'sign-b' }
			]
		});
	});

	it('engine: a camera row item is answered only when every sign is passed', () => {
		const two = playRun(
			row,
			startRun(row, at(0)),
			[
				{ t: 'answer', right: true, at: at(1) },
				{ t: 'answer', right: true, at: at(2) },
				{ t: 'next', at: at(3) }
			],
			noBest,
			n
		).state;
		expect(two.index).toBe(0);
		const three = playRun(
			row,
			two,
			[
				{ t: 'answer', right: true, at: at(4) },
				{ t: 'next', at: at(5) }
			],
			noBest,
			n
		).state;
		expect(three.index).toBe(1);
	});

	it('engine: a skip on a camera row after one passed sign counts the whole item as skipped', () => {
		const { state } = playRun(
			row,
			startRun(row, at(0)),
			[
				{ t: 'answer', right: true, at: at(1) },
				{ t: 'skip', at: at(2) }
			],
			noBest,
			n
		);
		expect(state).toMatchObject({
			index: 1,
			answers: [
				{ step: 0, right: true, sign: 'sign-a' },
				{ step: 0, right: false, skipped: true }
			]
		});
		expect(runResult(row, state, n).status).toBe('in-progress'); // F-268: a plan with no quiz step never passes the quiz
		expect(bestOf(row, state, n).signCheckPassed).toBe(false);
	});

	it('engine: bestOf reads camera answers: every item passed gives signCheckPassed and completed, a skipped item gives completed only, no answer yet gives neither', () => {
		const passed = playRun(qc, startRun(qc, at(0)), [...toCamera, { t: 'answer', right: true, at: at(4) }], noBest, n).state;
		expect(bestOf(qc, passed, n)).toMatchObject({ completed: true, quizPassed: true, signCheckPassed: true });
		const skipped = playRun(qc, startRun(qc, at(0)), [...toCamera, { t: 'skip', at: at(4) }], noBest, n).state;
		expect(bestOf(qc, skipped, n)).toMatchObject({ completed: true, quizPassed: true, signCheckPassed: false });
		const open = playRun(qc, startRun(qc, at(0)), toCamera, noBest, n).state;
		expect(bestOf(qc, open, n)).toMatchObject({ completed: false, quizPassed: true, signCheckPassed: false });
	});

	it('engine: a Final Quest camera item that is not passed counts as finished and not passed', () => {
		const fq: Plan = { ...qc, id: 'fq-1', activity: 'final' };
		const events = [
			...toCamera,
			{ t: 'answer' as const, right: false, at: at(4) },
			{ t: 'answer' as const, right: false, at: at(5) },
			{ t: 'answer' as const, right: false, at: at(6) },
			{ t: 'not-passed' as const, at: at(7) }
		];
		const { state } = playRun(fq, startRun(fq, at(0)), events, noBest, n);
		// FR-38, F-426: the run is finished, and 1 of 2 items is under the Final Quest's pass mark.
		expect(state.phase).toBe('done');
		expect(bestOf(fq, state, n)).toMatchObject({ completed: false, signCheckPassed: false });
		expect(runResult(fq, state, n).points).toBe(n.points.quizAnswer);
	});

	it("FR-53: the camera steps of a lesson go still letters, then moving letters, then words, each kind in the lesson's order", () => {
		const signs = ['sign-j', 'sign-a', 'sign-hello', 'sign-b'];
		const kinds: Record<string, Sign['kind']> = {
			'sign-j': 'moving-letter',
			'sign-a': 'still-letter',
			'sign-hello': 'word',
			'sign-b': 'still-letter'
		};
		const p = assemblePlan({ activity: 'lesson', id: 'l-order', intro: false, quizItems: [], signs, camera: new Set(signs), kinds });
		expect(p.steps).toEqual([
			{ kind: 'sign', sign: 'sign-j' },
			{ kind: 'sign', sign: 'sign-a' },
			{ kind: 'sign', sign: 'sign-hello' },
			{ kind: 'sign', sign: 'sign-b' },
			{ kind: 'camera', signs: ['sign-a'] },
			{ kind: 'camera', signs: ['sign-b'] },
			{ kind: 'camera', signs: ['sign-j'] },
			{ kind: 'camera', signs: ['sign-hello'] }
		]);
	});

	it("FR-53: with no kinds given the camera steps keep the lesson's order", () => {
		const signs = ['sign-j', 'sign-a', 'sign-hello', 'sign-b'];
		const p = assemblePlan({ activity: 'lesson', id: 'l-order', intro: false, quizItems: [], signs, camera: new Set(signs) });
		expect(p.steps.filter((s) => s.kind === 'camera')).toEqual([
			{ kind: 'camera', signs: ['sign-j'] },
			{ kind: 'camera', signs: ['sign-a'] },
			{ kind: 'camera', signs: ['sign-hello'] },
			{ kind: 'camera', signs: ['sign-b'] }
		]);
	});

	it("F-423, FR-53: a Challenge's row item samples up to 3 camera signs via rng before sorting easiest-first", () => {
		const signs = ['sign-j', 'sign-a', 'sign-b', 'sign-c', 'sign-d', 'sign-hello'];
		const kinds: Record<string, Sign['kind']> = {
			'sign-j': 'moving-letter',
			'sign-a': 'still-letter',
			'sign-b': 'still-letter',
			'sign-c': 'still-letter',
			'sign-d': 'still-letter',
			'sign-hello': 'word'
		};
		const p = assemblePlan({
			activity: 'challenge',
			id: 'ch-sample',
			intro: false,
			quizItems: [],
			signs,
			camera: new Set(signs),
			kinds,
			rng: replayRng([5, 2, 0])
		});
		expect(p.steps.at(-1)).toEqual({ kind: 'camera', signs: ['sign-b', 'sign-j', 'sign-hello'] });
	});

	const alphabetContent = (): { c: Content; allSigns: string[] } => {
		const letters = 'abcdefghijklmnopqrstuvwxyz'.split('');
		const allSigns = letters.map((ch) => `sign-${ch}`);
		const signsMap = new Map<string, Sign>(
			allSigns.map((id) => [
				id,
				{
					id,
					kind: id === 'sign-j' || id === 'sign-z' ? 'moving-letter' : 'still-letter',
					meaning: { en: id, fil: id, ceb: id },
					howTo: [
						{ en: '', fil: '', ceb: '' },
						{ en: '', fil: '', ceb: '' },
						{ en: '', fil: '', ceb: '' }
					],
					mistake: { en: '', fil: '', ceb: '' },
					draft: true
				}
			])
		);
		const l26: Lesson = { id: 'l26', topic: 't26', name: { en: '', fil: '', ceb: '' }, signs: allSigns };
		const t26: Topic = { id: 't26', card: 'alphabet', name: { en: '', fil: '', ceb: '' }, lessons: ['l26'], challenge: { id: 'ch26' } };
		const c26: Card = { id: 'alphabet', name: { en: '', fil: '', ceb: '' }, covers: { en: '', fil: '', ceb: '' }, topics: ['t26'], finalQuest: { id: 'fq26' } };
		return {
			c: { version: 1, signs: signsMap, lessons: new Map([['l26', l26]]), topics: new Map([['t26', t26]]), cards: new Map([['alphabet', c26]]), camera: [] },
			allSigns
		};
	};

	it('F-423, FR-128, FR-38: a Final Quest with 26 camera signs builds 15 quiz items (12 watch-pick + 3 match) and 5 sampled camera signs (20 total)', () => {
		const { c, allSigns } = alphabetContent();
		const p = buildPlan({ activity: 'final', id: 'fq26', c, n, camera: new Set(allSigns), rng: replayRng([3, 1, 4, 1, 5, 9, 2, 6]) });
		const watchPick = p.steps.filter((s) => s.kind === 'watch-pick');
		const match = p.steps.filter((s) => s.kind === 'match');
		const camera = p.steps.filter((s) => s.kind === 'camera');
		expect(watchPick).toHaveLength(12);
		expect(match).toHaveLength(3);
		expect(camera).toHaveLength(5);
		expect(p.steps).toHaveLength(20);
	});

	it('F-423: a Final Quest with 1 camera sign builds 19 quiz items and 1 camera sign (20 total), and with 0 camera signs keeps 15..20 quiz items', () => {
		const { c } = alphabetContent();
		const one = buildPlan({ activity: 'final', id: 'fq26', c, n, camera: new Set(['sign-a']), rng: replayRng([1, 2, 3]) });
		expect(one.steps.filter((s) => s.kind === 'watch-pick' || s.kind === 'match')).toHaveLength(19);
		expect(one.steps.filter((s) => s.kind === 'camera')).toHaveLength(1);
		expect(one.steps).toHaveLength(20);
		const zero26 = buildPlan({ activity: 'final', id: 'fq26', c, n, camera: new Set(), rng: replayRng([1, 2, 3]) });
		expect(zero26.steps).toHaveLength(20);
		const zero5 = buildPlan({ activity: 'final', id: 'fq1', c: content, n, camera: new Set(), rng: replayRng([1, 2, 3]) });
		expect(zero5.steps).toHaveLength(15);
	});

	it("F-423, FR-53: a Final Quest's 5 camera signs are sampled via rng before FR-53 still-before-moving sort", () => {
		const { c, allSigns } = alphabetContent();
		// Pick sign-z (index 25) and sign-j (index 9) among the 5 camera signs using a custom rng after quiz build.
		const p = assemblePlan({
			activity: 'final',
			id: 'fq26',
			intro: false,
			quizItems: [],
			signs: allSigns,
			camera: new Set(allSigns),
			kinds: Object.fromEntries([...c.signs].map(([id, s]) => [id, s.kind])),
			rng: replayRng([25, 9, 0, 1, 2]),
			maxCamera: n.quizSize.finalQuestCamera
		});
		const camSigns = p.steps.filter((s) => s.kind === 'camera').flatMap((s) => s.signs);
		expect(camSigns).toHaveLength(5);
		expect(camSigns).toContain('sign-z');
		expect(camSigns).toContain('sign-j');
		expect(camSigns.slice(-2)).toEqual(['sign-z', 'sign-j']);
	});
});

// FR-134, F-268: Sign Check later is a camera-only run of a lesson.
describe('camera-only run', () => {
	const cameraOnly = () => buildPlan({ activity: 'lesson', id: 'l1', c: content, n, camera: new Set(['b', 'd']), rng: replayRng([0]), cameraOnly: true });
	const passBoth = (p: Plan) =>
		playRun(
			p,
			startRun(p, at(0)),
			[
				{ t: 'answer', right: true, at: at(1) },
				{ t: 'next', at: at(2) },
				{ t: 'answer', right: true, at: at(3) },
				{ t: 'next', at: at(4) }
			],
			noBest,
			n
		).state;

	it('engine: assemblePlan with cameraOnly gives only the camera steps and no gateAfter', () => {
		const q = buildQuiz({ activity: 'quick', lesson: ['a', 'b', 'c', 'd', 'e'], topic: [], card: [] }, n, replayRng([0]));
		const p = assemblePlan({ activity: 'lesson', id: 'l1', intro: true, signs: ['a', 'b', 'c'], quizItems: q, camera: new Set(['a', 'c']), cameraOnly: true });
		expect(p).toEqual({ id: 'l1', activity: 'lesson', steps: [{ kind: 'camera', signs: ['a'] }, { kind: 'camera', signs: ['c'] }] });
		expect(cameraOnly().steps).toEqual([{ kind: 'camera', signs: ['b'] }, { kind: 'camera', signs: ['d'] }]);
		expect(cameraOnly().gateAfter).toBeUndefined();
	});
	it('engine: a plan with no quiz step never passes the quiz', () => {
		const p = cameraOnly();
		const s = passBoth(p);
		expect(s.phase).toBe('done');
		expect(runResult(p, s, n).passed).toBe(false);
		expect(bestOf(p, s, n)).toMatchObject({ quizPassed: false, completed: false, signCheckPassed: true });
	});
	it('engine: the best row of a camera-only run has quiz 0, stars 0 and quizPassed false', () => {
		const p = cameraOnly();
		expect(bestOf(p, passBoth(p), n)).toEqual({ quiz: 0, stars: 0, points: 2 * n.points.cameraItem, completed: false, quizPassed: false, signCheckPassed: true, passedAt: null });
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

describe('FR-38 F-426 Final Quest', () => {
	it('engine: F-426 runResult().passed aligns with bestOf on a 15+5 Final Quest at 11/15 quiz + 5/5 camera', () => {
		const letters = 'abcdefghijklmno'.split('');
		const steps: Plan['steps'] = [
			...letters.map((s, i) => ({ id: `q${i + 1}`, kind: 'watch-pick' as const, sign: s, options: [s, 'x', 'y'] })),
			...letters.slice(0, 5).map((s) => ({ kind: 'camera' as const, signs: [s] }))
		];
		const p: Plan = { id: 'fq1', activity: 'final', gateAfter: 14, steps };
		const events: Parameters<typeof playRun>[2][number][] = [];
		let t = 0;
		letters.forEach((_, q) => events.push({ t: 'answer', right: q < 11, at: at(t++) }, { t: 'next', at: at(t++) }));
		events.push({ t: 'next', at: at(t++) });
		for (let k = 0; k < 5; k++) events.push({ t: 'answer', right: true, at: at(t++) }, { t: 'next', at: at(t++) });
		const { state } = playRun(p, startRun(p, at(0)), events, noBest, n);
		expect(state.phase).toBe('done');
		expect(bestOf(p, state, n).completed).toBe(true);
		expect(runResult(p, state, n).passed).toBe(true);
	});
});
