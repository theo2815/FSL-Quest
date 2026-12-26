import { afterEach, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content, Sign, Topic } from '#lib/core/content.ts';
import { buildPlan } from '#lib/core/engine/plan.ts';
import type { RunState, SavedRun } from '#lib/core/engine/state.ts';
import type { SignNote } from '#lib/core/notes.ts';
import type { QuizItem } from '#lib/core/quizBuild.ts';
import { emptyCameraList, oneSignCameraList, replayRng } from '#lib/core/testkit.ts';
import { stopUnlocked } from '#lib/core/unlock.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore, type Store } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import { NO_LIVE, type SignChecker, type TryAnswer } from '#lib/signcheck/index.ts';
import { createStandInChecker } from '#lib/signcheck/standin.ts';
import { createLessonHolder, type LessonDeps, type LessonHolder, type LessonView } from './lesson.holder.svelte.ts';
import { badgeWords } from './quizview.ts';

// The lesson state holder (S2-10; F-010, F-187, F-188; FR-29 to FR-31, FR-56, FR-67, NFR-40) over the real Lesson 1
// content, the real numbers and a store in memory.
const L1 = 'lesson-alphabet-1';
const NOW = '2026-12-05T09:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = { ...loadContent('dev'), camera: [...emptyCameraList] };

// The memory store only chains promises, so one macrotask lets an event's saves finish.
const tick = () => new Promise((r) => setTimeout(r, 0));
const tap = async (f: () => void) => {
	f();
	await tick();
};

function deps(over: Partial<LessonDeps> = {}): LessonDeps {
	return {
		content,
		numbers,
		store: createStore(),
		clock,
		rng: replayRng([0]),
		online: () => true,
		nav: { home: vi.fn() },
		checker: () => createStandInChecker([]),
		...over
	};
}

async function started(d: LessonDeps = deps(), id = L1) {
	const h = createLessonHolder(d, id);
	await h.start();
	return h;
}

function viewOf<S extends LessonView['screen']>(h: LessonHolder, screen: S): Extract<LessonView, { screen: S }> {
	// The "Nice!" moment (LH-8) holds the signing screen for NICE_MS; its Skip moves on to the passed screen at once.
	if (screen === 'sign-passed' && h.view.screen === 'signing' && h.view.state.nice) h.view.events.onSkip();
	expect(h.view.screen).toBe(screen);
	return h.view as Extract<LessonView, { screen: S }>;
}

/** The note, then the five sign cards: the first question shows. */
async function toQuiz(h: LessonHolder) {
	await tap(viewOf(h, 'intro').events.onStart);
	for (let i = 0; i < 5; i++) await tap(viewOf(h, 'learn').events.onNext);
}

async function item(d: LessonDeps, id = L1) {
	const r = (await d.store.run.get(id))!;
	return r.plan.steps[r.state.index] as QuizItem;
}

/** Answers the question on screen. A wrong Match board pairs each sign with the next sign's meaning. */
async function answer(h: LessonHolder, d: LessonDeps, right: boolean, id = L1) {
	const it = await item(d, id);
	if (h.view.screen === 'watch-pick') {
		const i = h.view.state.options.findIndex((o) => (o.id === it.sign) === right);
		await tap(() => viewOf(h, 'watch-pick').events.onPick(i));
		return;
	}
	const { signs, meanings } = viewOf(h, 'match').state;
	for (let s = 0; s < signs.length; s++) {
		await tap(() => viewOf(h, 'match').events.onPick('sign', s));
		const id = right ? signs[s].id : signs[(s + 1) % signs.length].id;
		await tap(() => viewOf(h, 'match').events.onPick('meaning', meanings.findIndex((m) => m.id === id)));
	}
}

/** Answers the five questions, each followed by Next; the quiz result shows after the last. */
async function quiz(h: LessonHolder, d: LessonDeps, rights: readonly boolean[], id = L1) {
	for (const right of rights) {
		await answer(h, d, right, id);
		const v = h.view;
		if (v.screen !== 'watch-pick' && v.screen !== 'match') throw new Error(`no question on screen: ${v.screen}`);
		await tap(v.events.onNext);
	}
}

const ALL = [true, true, true, true, true];
const THREE = [true, true, true, false, false];

async function toSummary(d: LessonDeps, rights: readonly boolean[] = ALL) {
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, rights);
	await tap(viewOf(h, 'quiz-result').events.onGo);
	return h;
}

afterEach(() => setLang('en'));

it('lesson: the view is loading until start finishes', async () => {
	const h = createLessonHolder(deps(), L1);
	expect(h.view).toEqual({ screen: 'loading' });
	const p = h.start();
	expect(h.view.screen).toBe('loading');
	await p;
	expect(h.view.screen).toBe('intro');
});

it('lesson: FR-33 the first view of Lesson 1 is its intro note', async () => {
	const { state } = viewOf(await started(), 'intro');
	expect(state.note).toBe(content.lessons.get(L1)!.intro!.note.en);
	expect(state.header).toEqual({ title: { typed: 'Lesson 1 · A to E' }, part: 0, noCamera: true, offline: false, backup: 'on-phone' });
});

it('lesson: every step saves the run before the next screen shows', async () => {
	const d = deps();
	const real = d.store;
	const seen: string[] = [];
	const on: { h?: LessonHolder } = {};
	d.store = { ...real, run: { ...real.run, save: (id, r) => (seen.push(`${on.h?.view.screen} at save of step ${r.state.index}`), real.run.save(id, r)) } };
	const h = (on.h = await started(d));
	await tap(viewOf(h, 'intro').events.onStart);
	expect(seen).toEqual(['intro at save of step 1']);
	expect(viewOf(h, 'learn').state.sign.id).toBe('sign-a');
	await tap(viewOf(h, 'learn').events.onNext);
	expect(seen).toEqual(['intro at save of step 1', 'learn at save of step 2']);
	expect((await real.run.get(L1))!.state.index).toBe(2);
	expect(viewOf(h, 'learn').state.sign.id).toBe('sign-b');
});

it('lesson: a closed tab resumes on the same card with resumed true', async () => {
	const d = deps();
	const h1 = await started(d);
	await tap(viewOf(h1, 'intro').events.onStart);
	await tap(viewOf(h1, 'learn').events.onNext);
	await tap(viewOf(h1, 'learn').events.onNext);
	expect(viewOf(h1, 'learn').state.resumed).toBeFalsy();
	const h2 = await started(d);
	expect(viewOf(h2, 'learn').state.sign.id).toBe('sign-c');
	expect(viewOf(h2, 'learn').state.resumed).toBe(true);
	await tap(viewOf(h2, 'learn').events.onNext);
	expect(viewOf(h2, 'learn').state.resumed).toBeFalsy();
});

it('lesson: a run saved with its plan resumes with the same questions after the tab is killed, even when the random numbers would build other ones', async () => {
	const d = deps({ rng: replayRng([0]) });
	const h1 = await started(d);
	await toQuiz(h1);
	const first = (await d.store.run.get(L1))!.plan;
	const other = replayRng([3, 1, 2]);
	expect(buildPlan({ activity: 'lesson', id: L1, c: content, n: numbers, camera: new Set(), rng: replayRng([3, 1, 2]) }).steps).not.toEqual(first.steps);
	const h2 = await started({ ...d, rng: other });
	expect(viewOf(h2, 'watch-pick').state.options).toEqual(viewOf(h1, 'watch-pick').state.options);
	expect((await d.store.run.get(L1))!.plan).toEqual(first);
});

it('lesson: FR-29 a right pick marks the option right and a wrong pick marks it miss with the answer', async () => {
	const d = deps();
	const h = await started(d);
	await toQuiz(h);
	const q1 = await item(d);
	await answer(h, d, true);
	const right = viewOf(h, 'watch-pick').state;
	const label = (id: string) => content.signs.get(id)!.meaning.en;
	expect(right.options.find((o) => o.id === q1.sign)!.mark).toBe('right');
	expect(right.options.filter((o) => o.mark).length).toBe(1);
	expect(right.result).toEqual({ right: true, answer: label(q1.sign) });
	await tap(viewOf(h, 'watch-pick').events.onNext);
	const q2 = await item(d);
	await answer(h, d, false);
	const miss = viewOf(h, 'watch-pick').state;
	const picked = miss.options.find((o) => o.mark === 'miss')!;
	expect(picked.id).not.toBe(q2.sign);
	expect(miss.options.find((o) => o.id === q2.sign)!.mark).toBe('answer');
	expect(miss.result).toEqual({ right: false, answer: label(q2.sign) });
	expect((await d.store.run.get(L1))!.state.answers).toEqual([
		{ step: 6, right: true },
		{ step: 7, right: false }
	]);
});

it('lesson: a match board is one question and is right only when every pair is right the first time', async () => {
	for (const pairsRight of [true, false]) {
		const d = deps();
		const h = await started(d);
		await toQuiz(h);
		await quiz(h, d, [true, true, true, true]);
		const { signs, meanings } = viewOf(h, 'match').state;
		const pair = async (s: number, id: string) => {
			await tap(() => viewOf(h, 'match').events.onPick('sign', s));
			await tap(() => viewOf(h, 'match').events.onPick('meaning', meanings.findIndex((m) => m.id === id)));
		};
		if (pairsRight) for (let s = 0; s < 3; s++) await pair(s, signs[s].id);
		else {
			await pair(0, signs[1].id); // not a pair: both stay marked miss, and the pair is final
			await tap(() => viewOf(h, 'match').events.onPick('sign', 0)); // a marked item ignores taps
			expect(viewOf(h, 'match').state.signs[0]).toMatchObject({ mark: 'miss', chosen: undefined });
			expect((await d.store.run.get(L1))!.state.answers.some((a) => a.step === 10)).toBe(false); // settles once, at the end
			await pair(1, signs[0].id);
			await pair(2, signs[2].id);
		}
		const board = viewOf(h, 'match').state;
		expect(board.signs.every((x) => x.mark)).toBe(true);
		expect(board.meanings.every((x) => x.mark)).toBe(true);
		expect(board.signs[2].mark).toBe('right');
		const answers = (await d.store.run.get(L1))!.state.answers;
		expect(answers.filter((a) => a.step === 10)).toEqual([{ step: 10, right: pairsRight }]);
		expect(answers.length).toBe(5);
	}
});

it('lesson: the quiz box names a draft sign without a picture', async () => {
	expect(content.signs.get('sign-standin-1')!.media).toBeUndefined();
	const d = deps({ content: withMedia(() => undefined) });
	const h = await started(d);
	await toQuiz(h);
	const q1 = await item(d);
	expect(viewOf(h, 'watch-pick').state.box).toBe(`Stand-in: ${content.signs.get(q1.sign)!.meaning.en}`);
});

it('lesson: a draft still-letter with stand-in photos gets s12.photo on Learn and neutral quizPhoto labels on quizzes', async () => {
	const d = deps();
	const h = await started(d);
	await tap(viewOf(h, 'intro').events.onStart);
	const { sign } = viewOf(h, 'learn').state;
	expect(content.signs.get('sign-a')).toMatchObject({
		kind: 'still-letter',
		draft: true,
		media: { photo: 'media/alphabet/a.webp', quizPhoto: 'media/alphabet/a-quiz.webp' }
	});
	expect(sign).toMatchObject({
		id: 'sign-a',
		word: 'Letter A',
		others: ['Letrang A', 'Letra A'],
		box: 'Signer photo: Letter A',
		photo: true,
		photoSrc: 'media/alphabet/a.webp'
	});
	expect(sign.howTo).toEqual(['Draft line 1, not reviewed yet', 'Draft line 2, not reviewed yet', 'Draft line 3, not reviewed yet']);
	for (let i = 0; i < 5; i++) await tap(viewOf(h, 'learn').events.onNext);
	const q1 = await item(d);
	expect(viewOf(h, 'watch-pick').state).toMatchObject({
		photo: true,
		box: 'Signer photo for question 1',
		photoSrc: content.signs.get(q1.sign)!.media!.quizPhoto
	});
	await quiz(h, d, [true, true, true, true]);
	const matchSigns = viewOf(h, 'match').state.signs;
	expect(matchSigns[0].label).toBe('Sign 1');
	expect(matchSigns.every((s) => s.photo && s.photoSrc?.endsWith('-quiz.webp'))).toBe(true);
});

it('lesson: a sign that is not draft gets no stand-in label', async () => {
	const reviewed: Content = {
		...content,
		signs: new Map([...content.signs].map(([id, s]) => [id, { ...s, draft: false, media: undefined }]))
	};
	const d = deps({ content: reviewed });
	const h = await started(d);
	await toQuiz(h);
	expect(viewOf(h, 'watch-pick').state.box).toBe('Signer photo for question 1');
	await quiz(h, d, [true, true, true, true]);
	expect(viewOf(h, 'match').state.signs.some((s) => s.label.startsWith('Stand-in'))).toBe(false);
});

it('lesson: under 60 percent shows the not passed result and retry restarts the quiz only', async () => {
	const d = deps();
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, [false, false, false, true, true]);
	const { state } = viewOf(h, 'quiz-result');
	expect(state).toMatchObject({ right: 2, total: 5, need: 3 });
	expect(state.passed).toBeUndefined();
	expect(await d.store.best.get(L1)).toMatchObject({ quizPassed: false, completed: false });
	await tap(viewOf(h, 'quiz-result').events.onRetry);
	expect(viewOf(h, 'watch-pick').state.count).toEqual({ n: 1, total: 5 });
	const saved = (await d.store.run.get(L1))!.state;
	expect(saved).toMatchObject({ index: 6, phase: 'quiz', answers: [] });
	for (let q = 0; q < 4; q++) {
		await answer(h, d, true);
		await tap(viewOf(h, 'watch-pick').events.onNext);
	}
	await started(d); // closed before the last answer of the retry: not passed until the quiz is settled
	expect(await d.store.best.get(L1)).toMatchObject({ quizPassed: false, completed: false });
});

it('FR-48 lesson: a passed quiz in a lesson with no camera step completes the lesson and the header has noCamera', async () => {
	const d = deps();
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, ALL);
	const result = viewOf(h, 'quiz-result').state;
	expect(result).toMatchObject({ right: 5, total: 5, need: 3, passed: { stars: 3, points: 50 } });
	expect(result.header).toMatchObject({ part: 1, noCamera: true });
	await tap(viewOf(h, 'quiz-result').events.onGo);
	const summary = viewOf(h, 'summary').state;
	expect(summary).toMatchObject({ lesson: 1, stars: 3, points: 50, mastered: true, opened: true, again: false });
	expect(summary.header).toMatchObject({ part: 1, noCamera: true });
	expect(await d.store.best.get(L1)).toMatchObject({ quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true });
});

it('NFR-51 lesson: with a one-sign camera list the plan ends with a camera step for that sign and the header drops noCamera', async () => {
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') } });
	const h = await started(d);
	const intro = viewOf(h, 'intro');
	expect(intro.state.header.noCamera).toBeUndefined();
	await tap(intro.events.onStart);
	expect((await d.store.run.get(L1))!.plan.steps.at(-1)).toEqual({ kind: 'camera', signs: ['sign-a'] });
});

it('lesson: a normal build ignores draft camera entries even when passed in content', async () => {
	vi.stubGlobal('__FSLQ_BUILD__', 'normal');
	try {
		const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') } });
		const h = await started(d);
		const intro = viewOf(h, 'intro');
		expect(intro.state.header.noCamera).toBe(true);
		await tap(intro.events.onStart);
		expect((await d.store.run.get(L1))!.plan.steps.some((s) => s.kind === 'camera')).toBe(false);
	} finally {
		vi.unstubAllGlobals();
	}
});

it('lesson: a replay with fewer right answers keeps the higher stars', async () => {
	const d = deps();
	await tap(viewOf(await toSummary(d), 'summary').events.onContinue);
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, THREE);
	expect(viewOf(h, 'quiz-result').state.passed).toEqual({ stars: 1 }); // this run's stars
	await tap(viewOf(h, 'quiz-result').events.onGo);
	expect(viewOf(h, 'summary').state.stars).toBe(3); // the best's
	expect((await d.store.best.get(L1))!.stars).toBe(3);
});

it('lesson: a replay shows again and no points', async () => {
	const d = deps();
	await tap(viewOf(await toSummary(d), 'summary').events.onContinue);
	const h = await toSummary(d, ALL);
	const summary = viewOf(h, 'summary').state;
	expect(summary.again).toBe(true);
	expect(summary.opened).toBe(false);
	expect(summary.points).toBeUndefined();
	expect((await d.store.run.get(L1))!.state.result).toMatchObject({ pointsAdded: 0, again: true });
	expect((await d.store.best.get(L1))!.points).toBe(50);
});

it('lesson: killed between the run save and the best save, reopening rebuilds the summary and merges once', async () => {
	const store: Store = createStore();
	const killed: Store = { ...store, best: { ...store.best, save: (_id, b) => Promise.resolve(b) } }; // the tab dies before the best is written
	const d1 = deps({ store: killed });
	const h1 = await started(d1);
	await toQuiz(h1);
	await quiz(h1, d1, ALL);
	expect(viewOf(h1, 'quiz-result').state.passed).toEqual({ stars: 3, points: 50 });
	expect(await store.best.get(L1)).toBeUndefined();
	const h2 = await started(deps({ store }));
	expect(viewOf(h2, 'quiz-result').state.passed).toEqual({ stars: 3, points: 50 });
	expect(await store.best.get(L1)).toMatchObject({ points: 50, stars: 3, completed: true });
	await tap(viewOf(h2, 'quiz-result').events.onGo);
	expect(viewOf(h2, 'summary').state).toMatchObject({ stars: 3, points: 50, opened: true });
	expect((await store.best.get(L1))!.points).toBe(50);
});

it('lesson: killed after both saves, reopening shows the same summary and the points are not counted twice', async () => {
	const shown = viewOf(await toSummary(deps()), 'summary').state; // the same run, never killed
	const d = deps();
	const h1 = await started(d);
	await toQuiz(h1);
	await quiz(h1, d, ALL); // the run and the best are saved; the tab dies on the quiz result
	const best = await d.store.best.get(L1);
	const h2 = await started(d);
	await tap(viewOf(h2, 'quiz-result').events.onGo);
	expect(viewOf(h2, 'summary').state).toEqual(shown);
	expect(await d.store.best.get(L1)).toEqual(best);
	expect((await d.store.run.get(L1))!.state.result!.pointsAdded).toBe(50);
});

it('lesson: a run left at the summary shows the summary again after a reload', async () => {
	const d = deps();
	const shown = viewOf(await toSummary(d, THREE), 'summary').state;
	expect((await d.store.run.get(L1))!.state.phase).toBe('done');
	const h2 = await started(d);
	expect(viewOf(h2, 'summary').state).toEqual(shown);
	expect(shown).toMatchObject({ stars: 1, points: 30 });
});

it('lesson: finishing the last Alphabet lesson with 1 star says the three other courses opened (FR-23, F-061)', async () => {
	const d = deps();
	const one = { quiz: 3, stars: 1, points: 30, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };
	for (let i = 1; i <= 5; i++) await d.store.best.save(`lesson-alphabet-${i}`, one);
	const h = await started(d, 'lesson-alphabet-6');
	for (let i = 0; i < 3; i++) await tap(viewOf(h, 'learn').events.onNext);
	await quiz(h, d, THREE, 'lesson-alphabet-6');
	await tap(viewOf(h, 'quiz-result').events.onGo);
	const { state } = viewOf(h, 'summary');
	expect(state.stars).toBe(1);
	expect(state.cardsOpened).toEqual(['Everyday FSL', 'FSL for School', 'FSL for Healthcare']);
});

it('lesson: Perfect Lesson is earned at 3 stars when the lesson has no camera sign', async () => {
	const d = deps();
	const h = await toSummary(d, ALL);
	const v = viewOf(h, 'summary');
	expect(v.state.badges).toEqual([{ name: 'Perfect Lesson', rule: 'Get 3 stars and Mastered in one lesson' }]);
	expect(v.state.cardsOpened).toBeUndefined();
	expect((await d.store.badges.all()).map((b) => b.id)).toEqual(['perfect']);
	await tap(v.events.onSeeBadge);
	expect(viewOf(h, 'summary').sheet?.state.badges).toEqual(v.state.badges);
	await tap(viewOf(h, 'summary').sheet!.events.onOk);
	expect(viewOf(h, 'summary').sheet).toBeUndefined();
});

it('lesson: Continue on the summary clears the run and calls nav.home with replace true', async () => {
	const home = vi.fn();
	const d = deps({ nav: { home } });
	const h = await toSummary(d);
	await tap(viewOf(h, 'summary').events.onContinue);
	expect(await d.store.run.get(L1)).toBeUndefined();
	expect(home).toHaveBeenCalledWith(true);
});

it('lesson: next names the topic Challenge for the last lesson of a topic and the next lesson otherwise', async () => {
	expect(viewOf(await toSummary(deps()), 'summary').state.next).toBe('Lesson 2 · F to J');
	const topic = content.topics.get('topic-alphabet-1')!;
	const one: Content = { ...content, topics: new Map([[topic.id, { ...topic, lessons: [L1] } satisfies Topic]]) };
	expect(viewOf(await toSummary(deps({ content: one })), 'summary').state.next).toBe('Next: Challenge, A to O');
});

it('lesson: a missed sign joins the notes and leaves when answered right', async () => {
	const d = deps();
	const h = await started(d);
	await toQuiz(h);
	const q1 = await item(d);
	await quiz(h, d, [false, false, false, false, false]);
	expect((await d.store.notes.all()).find((x) => x.sign === q1.sign)).toEqual({ sign: q1.sign, missed: true, missedAt: NOW, firstTryPass: false });
	expect((await d.store.notes.all()).length).toBe(5);
	await tap(viewOf(h, 'quiz-result').events.onRetry);
	expect((await item(d)).sign).toBe(q1.sign);
	await answer(h, d, true);
	expect((await d.store.notes.all()).find((x) => x.sign === q1.sign)).toMatchObject({ missed: false, missedAt: null });
});

it('lesson: a saved note whose sign ID is no longer in the content is ignored, not an error', async () => {
	const d = deps();
	const gone: SignNote = { sign: 'sign-gone', missed: true, missedAt: NOW, firstTryPass: false };
	await d.store.notes.save(gone);
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, ALL);
	expect(viewOf(h, 'quiz-result').state.passed).toEqual({ stars: 3, points: 50 });
	expect((await d.store.notes.all()).find((x) => x.sign === 'sign-gone')).toEqual(gone);
});

it('lesson: the header offline chip follows online()', async () => {
	let on = true;
	const h = await started(deps({ online: () => on }));
	expect(viewOf(h, 'intro').state.header.offline).toBe(false);
	on = false;
	expect(viewOf(h, 'intro').state.header.offline).toBe(true);
});

it('lesson: the words follow the text language', async () => {
	const h = await started();
	await tap(viewOf(h, 'intro').events.onStart);
	setLang('fil');
	const { state } = viewOf(h, 'learn');
	expect(state.header.title).toEqual({ typed: 'Aralin 1 · A hanggang E' });
	expect(state.sign).toMatchObject({ word: 'Letrang A', others: ['Letter A', 'Letra A'], box: 'Larawan ng signer: Letrang A' });
	expect(state.sign.howTo[0]).toBe('Draft na linya 1, hindi pa nasusuri');
	const hNoMedia = await started(deps({ content: withMedia(() => undefined) }));
	await tap(viewOf(hNoMedia, 'intro').events.onStart);
	expect(viewOf(hNoMedia, 'learn').state.sign.box).toBe('Pamalit: Letrang A');
});

it('lesson: an unknown lesson id gives the missing view and writes no row', async () => {
	for (const id of ['lesson-nope', '__proto__', 'constructor', '']) {
		const d = deps();
		const saves = [vi.spyOn(d.store.run, 'save'), vi.spyOn(d.store.best, 'save'), vi.spyOn(d.store.notes, 'save')];
		const h = await started(d, id);
		expect(h.view).toEqual({ screen: 'missing' });
		for (const s of saves) expect(s).not.toHaveBeenCalled();
		expect(await d.store.run.latest()).toBeUndefined();
		expect((await d.store.best.all()).size).toBe(0);
	}
});

it('lesson: with refused storage the run still works in memory', async () => {
	const home = vi.fn();
	const d = deps({ store: createStore(), nav: { home } }); // no database: what openDb gives when the browser refuses storage
	const h = await toSummary(d);
	expect(d.store.mode()).toBe('memory');
	expect(viewOf(h, 'summary').state).toMatchObject({ stars: 3, points: 50 });
	await tap(viewOf(h, 'summary').events.onContinue);
	expect(home).toHaveBeenCalledWith(true);
});

it('lesson: an edited run row that does not fit the lesson is ignored and the lesson starts again', async () => {
	const d = deps();
	const plan = buildPlan({ activity: 'lesson', id: L1, c: content, n: numbers, camera: new Set(), rng: replayRng([0]) });
	const state: RunState = { v: 1, index: 3, phase: 'learn', answers: [], tries: 0, matched: 0, savedAt: NOW };
	const match = plan.steps.findIndex((s) => s.kind === 'match');
	const edited: SavedRun[] = [
		{ plan: { ...plan, id: 'lesson-other' }, state }, // another plan saved under this lesson's key
		{ plan: { ...plan, steps: plan.steps.map((s, i) => (i === match ? { ...(s as QuizItem), options: ['sign-a', 'sign-b', 'sign-c', 'sign-d'] } : s)) }, state }, // a 4-pair board
		{ plan: { ...plan, steps: [], gateAfter: undefined }, state: { ...state, index: 0 } }, // nothing to show
		{ plan: { ...plan, steps: plan.steps.map((s) => (s.kind === 'watch-pick' ? { ...s, sign: 'sign-gone' } : s)) }, state }, // a question of a sign the content lacks
		{ plan, state: { ...state, phase: 'done', result: { stars: 0, pointsAdded: 0, again: false, passed: false } } } // a summary of no pass
	];
	for (const row of edited) {
		await d.store.run.save(L1, row);
		const h = await started(d);
		expect(viewOf(h, 'intro').state.note).toBe(content.lessons.get(L1)!.intro!.note.en);
	}
});

/** Copy of content with per-sign media patched in memory (keeps shared/content/signs untouched). */
function withMedia(patch: (s: Sign) => Sign['media']): Content {
	return { ...content, signs: new Map([...content.signs].map(([id, s]) => [id, { ...s, media: patch(s) }])) };
}

it('lesson: still-letter with photo and quizPhoto uses s12.photo on Learn and quizPhoto with neutral labels on quizzes', async () => {
	const photos = withMedia((s) => {
		const letter = s.id.replace('sign-', '');
		return s.id.length === 6 ? { photo: `media/alphabet/${letter}.webp`, quizPhoto: `media/alphabet/${letter}-quiz.webp` } : s.media;
	});
	const d = deps({ content: photos });
	const h = await started(d);
	await tap(viewOf(h, 'intro').events.onStart);
	const learn = viewOf(h, 'learn').state.sign;
	expect(learn).toMatchObject({ id: 'sign-a', photo: true, photoSrc: 'media/alphabet/a.webp', box: 'Signer photo: Letter A' });

	for (let i = 0; i < 5; i++) await tap(viewOf(h, 'learn').events.onNext);
	const q1 = await item(d);
	const letter1 = q1.sign.replace('sign-', '');
	const wp = viewOf(h, 'watch-pick').state;
	expect(wp.photo).toBe(true);
	expect(wp.photoSrc).toBe(`media/alphabet/${letter1}-quiz.webp`);
	expect(wp.box).toBe('Signer photo for question 1');

	await quiz(h, d, [true, true, true, true]);
	const match = viewOf(h, 'match').state;
	expect(match.signs.map((s) => s.label)).toEqual(['Sign 1', 'Sign 2', 'Sign 3']);
	for (const s of match.signs) {
		const letter = s.id.replace('sign-', '');
		expect(s.photo).toBe(true);
		expect(s.photoSrc).toBe(`media/alphabet/${letter}-quiz.webp`);
	}

	// Without quizPhoto, quizzes fall back to media.photo with neutral labels.
	const photoOnly = withMedia((s) => (s.id.length === 6 ? { photo: `media/alphabet/${s.id.replace('sign-', '')}.webp` } : s.media));
	const d2 = deps({ content: photoOnly });
	const h2 = await started(d2);
	await toQuiz(h2);
	const q2 = await item(d2);
	expect(viewOf(h2, 'watch-pick').state).toMatchObject({
		photo: true,
		photoSrc: `media/alphabet/${q2.sign.replace('sign-', '')}.webp`,
		box: 'Signer photo for question 1'
	});
});

it('lesson: moving-letter with photo/quizPhoto and no video sets photo true and photoSrc on Learn and quizzes', async () => {
	const L2 = 'lesson-alphabet-2';
	const photos = withMedia((s) => {
		const letter = s.id.replace('sign-', '');
		return s.id.length === 6 ? { photo: `media/alphabet/${letter}.webp`, quizPhoto: `media/alphabet/${letter}-quiz.webp` } : s.media;
	});
	const d = deps({ content: photos });
	const h = await started(d, L2);
	// Lesson 2 has no intro note; advance 4 cards (F, G, H, I) to reach moving-letter J.
	for (let i = 0; i < 4; i++) await tap(viewOf(h, 'learn').events.onNext);
	const learnJ = viewOf(h, 'learn').state.sign;
	expect(photos.signs.get('sign-j')!.kind).toBe('moving-letter');
	expect(learnJ).toMatchObject({ id: 'sign-j', photo: true, photoSrc: 'media/alphabet/j.webp', box: 'Signer photo: Letter J' });

	// Step through quiz items until sign-j appears in WatchPick or Match.
	await tap(viewOf(h, 'learn').events.onNext);
	let sawJ = false;
	for (let i = 0; i < 5; i++) {
		const v = h.view;
		if (v.screen === 'watch-pick') {
			const q = await item(d, L2);
			if (q.sign === 'sign-j') {
				expect(v.state).toMatchObject({ photo: true, photoSrc: 'media/alphabet/j-quiz.webp' });
				expect(v.state.box).not.toContain('Letter J');
				sawJ = true;
			}
		} else if (v.screen === 'match') {
			const mj = v.state.signs.find((s) => s.id === 'sign-j');
			if (mj) {
				expect(mj).toMatchObject({ photo: true, photoSrc: 'media/alphabet/j-quiz.webp' });
				expect(mj.label).toMatch(/^Sign [1-3]$/);
				sawJ = true;
			}
		}
		await answer(h, d, true, L2);
		const cur = h.view;
		if (cur.screen === 'watch-pick' || cur.screen === 'match') await tap(cur.events.onNext);
	}
	expect(sawJ).toBe(true);
});

it('lesson: a sign with media.video and media.photo keeps photo false and omits photoSrc', async () => {
	const withVideo = withMedia((s) =>
		s.id.length === 6 ? { video: `media/alphabet/${s.id.replace('sign-', '')}.mp4`, photo: 'media/alphabet/a.webp', quizPhoto: 'media/alphabet/a-quiz.webp' } : s.media
	);
	const d = deps({ content: withVideo });
	const h = await started(d);
	await tap(viewOf(h, 'intro').events.onStart);
	const learn = viewOf(h, 'learn').state.sign;
	expect(learn.photo).toBe(false);
	expect('photoSrc' in learn).toBe(false);
	expect(learn.video).toBe('media/alphabet/a.mp4');

	for (let i = 0; i < 5; i++) await tap(viewOf(h, 'learn').events.onNext);
	const wp = viewOf(h, 'watch-pick').state;
	expect(wp.photo).toBe(false);
	expect('photoSrc' in wp).toBe(false);

	await quiz(h, d, [true, true, true, true]);
	for (const s of viewOf(h, 'match').state.signs) {
		expect(s.photo).toBe(false);
		expect('photoSrc' in s).toBe(false);
	}
});

it('lesson: a draft moving-letter without photo or video falls back to stand-in with photo false and no photoSrc', async () => {
	const h = await started(deps({ content: withMedia(() => undefined) }), 'lesson-alphabet-2');
	for (let i = 0; i < 4; i++) await tap(viewOf(h, 'learn').events.onNext);
	const learnJ = viewOf(h, 'learn').state.sign;
	expect(learnJ).toMatchObject({ id: 'sign-j', photo: false, box: 'Stand-in: Letter J' });
	expect('photoSrc' in learnJ).toBe(false);
});

it('lesson: toggling half speed on a video sign does not carry half true onto a photo sign', async () => {
	const mixed = withMedia((s) =>
		s.id === 'sign-a'
			? { video: 'media/alphabet/a.mp4' }
			: s.id === 'sign-b'
				? { photo: 'media/alphabet/b.webp' }
				: s.media
	);
	const h = await started(deps({ content: mixed }));
	await tap(viewOf(h, 'intro').events.onStart);
	expect(viewOf(h, 'learn').state.sign.photo).toBe(false);
	await tap(viewOf(h, 'learn').events.onHalf);
	expect(viewOf(h, 'learn').state.half).toBe(true);
	await tap(viewOf(h, 'learn').events.onNext);
	const photoCard = viewOf(h, 'learn').state;
	expect(photoCard.sign).toMatchObject({ id: 'sign-b', photo: true, photoSrc: 'media/alphabet/b.webp' });
	expect(photoCard.half).toBe(false);
	await tap(viewOf(h, 'learn').events.onBack);
	expect(viewOf(h, 'learn').state.half).toBe(true);
});

async function toCameraStep(d: LessonDeps) {
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, ALL);
	await tap(viewOf(h, 'quiz-result').events.onGo);
	return h;
}

it('lesson: after the quiz result the next screen is the camera permission, never loading', async () => {
	let resolveStart!: () => void;
	let resolveTry!: (a: TryAnswer) => void;
	const tries: (() => Promise<TryAnswer>)[] = [
		() => new Promise<TryAnswer>((r) => (resolveTry = r)),
		() => Promise.resolve({ kind: 'matched' })
	];
	let call = 0;
	const custom: SignChecker = {
		state: 'loading',
		stream: null,
		onState: () => () => {},
		start: () => new Promise<void>((r) => (resolveStart = r)),
		tryOnce: () => tries[call++](),
		stop: vi.fn(),
		openLive: () => NO_LIVE
	};
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => custom });
	const h = await toCameraStep(d);
	const perm = viewOf(h, 'camera-permission');
	expect('onSkip' in perm.events).toBe(true);
	expect(perm.state.header.part).toBe(2);

	perm.events.onTurnOn();
	const loading = viewOf(h, 'checker-loading');
	expect('onSkip' in loading.events).toBe(true);

	resolveStart();
	await tick();
	const ready = viewOf(h, 'sign-check-ready');
	expect('onSkip' in ready.events).toBe(true);

	ready.events.onStart();
	const signing = viewOf(h, 'signing');
	expect('onSkip' in signing.events).toBe(true);

	resolveTry({ kind: 'not-matched', hint: 'light' });
	await tick();
	const missed = viewOf(h, 'sign-missed');
	expect('onSkip' in missed.events).toBe(true);

	missed.events.onTryAgain();
	await tick();
	const passed = viewOf(h, 'sign-passed');
	expect('onSkip' in passed.events).toBe(true);
	h.stop();
});

it("FR-39 lesson: Turn on the camera reaches the ready screen with the sign's word", async () => {
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => createStandInChecker([{ kind: 'matched' }]) });
	const h = await toCameraStep(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const ready = viewOf(h, 'sign-check-ready').state;
	expect(ready.sign).toEqual({ id: 'sign-a', word: 'Letter A' });
	expect(ready.photoSrc).toBe('media/alphabet/a.webp');
	h.stop();
});

it('lesson: a refused camera shows the problem screen and Skip for now', async () => {
	const d = deps({
		content: { ...content, camera: oneSignCameraList('sign-a') },
		checker: () => createStandInChecker([], { failStart: 'refused' })
	});
	const h = await toCameraStep(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const problem = viewOf(h, 'camera-problem');
	expect(problem.state.problem).toBe('refused');
	expect('onSkip' in problem.events).toBe(true);
	h.stop();
});

it('lesson: Skip for now shows the skipped screen and Continue shows the summary', async () => {
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => createStandInChecker([{ kind: 'matched' }]) });
	const h = await toCameraStep(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onSkip);
	const skipped = viewOf(h, 'skipped');
	expect(skipped.state.lesson).toBe(1);
	await tap(skipped.events.onContinue);
	const summary = viewOf(h, 'summary').state;
	expect(summary.lesson).toBe(1);
	expect(summary.mastered).toBe(false);
	h.stop();
});

it('lesson: Close on a camera screen stops the camera and goes home', async () => {
	const checker = createStandInChecker([{ kind: 'matched' }]);
	const home = vi.fn();
	const d = deps({
		content: { ...content, camera: oneSignCameraList('sign-a') },
		checker: () => checker,
		nav: { home }
	});
	const h = await toCameraStep(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const ready = viewOf(h, 'sign-check-ready');
	expect(checker.stops).toBe(0);
	ready.events.onClose();
	expect(checker.stops).toBe(1);
	expect(home).toHaveBeenCalledTimes(1);
	// Stopping a holder while a save is pending never starts the checker afterward.
	let releaseSave!: () => void;
	const store = createStore();
	const slowStore: Store = {
		...store,
		run: {
			...store.run,
			save: (id, r) => new Promise<void>((res) => (releaseSave = () => void store.run.save(id, r).then(res)))
		}
	};
	const lateChecker = vi.fn(() => createStandInChecker([{ kind: 'matched' }]));
	const d2 = deps({
		content: { ...content, camera: [{ sign: 'sign-a', state: 'draft' }, { sign: 'sign-b', state: 'draft' }] },
		store,
		checker: lateChecker
	});
	const h2 = await toCameraStep(d2);
	await tap(viewOf(h2, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h2, 'sign-check-ready').events.onStart);
	const passed = viewOf(h2, 'sign-passed');
	d2.store = slowStore;
	passed.events.onNext();
	h2.stop();
	releaseSave();
	await tick();
	expect(lateChecker).toHaveBeenCalledTimes(1);
});

it('lesson: a hidden page stops the camera during a camera step', async () => {
	const docTarget = Object.assign(new EventTarget(), { visibilityState: 'visible' });
	const winTarget = new EventTarget();
	vi.stubGlobal('document', docTarget);
	vi.stubGlobal('addEventListener', winTarget.addEventListener.bind(winTarget));
	vi.stubGlobal('removeEventListener', winTarget.removeEventListener.bind(winTarget));
	try {
		const checker = createStandInChecker([{ kind: 'matched' }]);
		const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => checker });
		const h = await toCameraStep(d);
		await tap(viewOf(h, 'camera-permission').events.onTurnOn);
		viewOf(h, 'sign-check-ready');
		expect(checker.stops).toBe(0);
		docTarget.visibilityState = 'hidden';
		docTarget.dispatchEvent(new Event('visibilitychange'));
		expect(checker.stops).toBe(1);
		viewOf(h, 'camera-permission');
		h.stop();
	} finally {
		vi.unstubAllGlobals();
	}
});

it('lesson: a resumed run at a camera step shows the permission screen again', async () => {
	const checker = createStandInChecker([{ kind: 'matched' }]);
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => checker });
	const h1 = await toCameraStep(d);
	await tap(viewOf(h1, 'camera-permission').events.onTurnOn);
	viewOf(h1, 'sign-check-ready');
	h1.stop();

	const fresh = createStandInChecker([{ kind: 'matched' }]);
	const h2 = await started({ ...d, checker: () => fresh });
	viewOf(h2, 'camera-permission');
	expect(fresh.starts).toBe(0);
	h2.stop();
});

// S3-12b (F-194, F-200, F-204): the best row, the notes and the rewards of a lesson's camera step, and the camera chip.
const camDeps = (script: TryAnswer[], over: Partial<LessonDeps> = {}) =>
	deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => createStandInChecker(script), ...over });

/** From the camera permission to the first try's answer. */
async function signOnce(h: LessonHolder) {
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
}

const noteOf = async (d: LessonDeps, sign: string) => (await d.store.notes.all()).find((x) => x.sign === sign);

it('lesson: quiz passed plus Skip for now is completed, not mastered, and the next stop opens', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onSkip);
	expect(await d.store.best.get(L1)).toMatchObject({ completed: true, quizPassed: true, signCheckPassed: false });
	await tap(viewOf(h, 'skipped').events.onContinue);
	expect(viewOf(h, 'summary').state.mastered).toBe(false);
	expect(stopUnlocked('lesson-alphabet-2', await d.store.best.all(), d.content, numbers)).toBe(true);
	h.stop();
});

it('lesson: a camera pass sets signCheckPassed and the summary reads mastered', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	expect(await d.store.best.get(L1)).toMatchObject({ completed: true, quizPassed: true, signCheckPassed: true });
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(viewOf(h, 'summary').state.mastered).toBe(true);
	h.stop();
});

it('lesson: a camera pass on try 1 writes firstTryPass for the sign', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	expect(await noteOf(d, 'sign-a')).toEqual({ sign: 'sign-a', missed: false, missedAt: null, firstTryPass: true });
	h.stop();
});

it('lesson: a camera pass on try 2 writes no firstTryPass', async () => {
	const d = camDeps([{ kind: 'not-matched', hint: 'light' }, { kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	await tap(viewOf(h, 'sign-missed').events.onTryAgain);
	viewOf(h, 'sign-passed');
	expect(await noteOf(d, 'sign-a')).toEqual({ sign: 'sign-a', missed: false, missedAt: null, firstTryPass: false });
	h.stop();
});

it('lesson: a camera miss writes a missed note for the sign', async () => {
	const d = camDeps([{ kind: 'not-matched', hint: 'light' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	viewOf(h, 'sign-missed');
	expect(await noteOf(d, 'sign-a')).toEqual({ sign: 'sign-a', missed: true, missedAt: NOW, firstTryPass: false });
	h.stop();
});

it('lesson: the tenth first-try camera pass earns the Camera badge and the summary shows it', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	for (let i = 0; i < numbers.badges.cameraProSigns - 1; i++) await d.store.notes.save({ sign: `sign-x${i}`, missed: false, missedAt: null, firstTryPass: true });
	const h = await toCameraStep(d);
	expect((await d.store.badges.all()).map((b) => b.id)).not.toContain('camera');
	await signOnce(h);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect((await d.store.badges.all()).map((b) => b.id)).toContain('camera');
	expect(viewOf(h, 'summary').state.badges).toContainEqual(badgeWords('camera'));
	h.stop();
});

/** Lessons 1 to 5 of the Alphabet completed, so the sixth opens the other courses. */
async function fiveDone(store: Store) {
	const one = { quiz: 3, stars: 1, points: 30, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };
	for (let i = 1; i <= 5; i++) await store.best.save(`lesson-alphabet-${i}`, one);
}

/** The last Alphabet lesson, closed on the passed screen of its only camera sign: the run is still at the camera step. */
async function closedOnPassed() {
	const L6 = 'lesson-alphabet-6';
	const d = camDeps([{ kind: 'matched' }]);
	d.content = { ...d.content, camera: oneSignCameraList(content.lessons.get(L6)!.signs[0]) };
	await fiveDone(d.store);
	const h = await started(d, L6);
	while (h.view.screen === 'intro' || h.view.screen === 'learn') await tap(h.view.screen === 'intro' ? h.view.events.onStart : h.view.events.onNext);
	await quiz(h, d, ALL, L6);
	await tap(viewOf(h, 'quiz-result').events.onGo);
	await signOnce(h);
	viewOf(h, 'sign-passed');
	h.stop();
	expect((await d.store.run.get(L6))!.state.phase).toBe('camera');
	return { d, L6 };
}

it('lesson: closed on its last passed screen, it reopens at a summary that names its badges and opened cards, once (FR-58, FR-59)', async () => {
	const { d, L6 } = await closedOnPassed();
	expect(await d.store.badges.all()).toEqual([]);
	const { state } = viewOf(await started(d, L6), 'summary');
	expect(state.mastered).toBe(true);
	expect(state.badges).toEqual([badgeWords('first'), badgeWords('perfect')]);
	expect(state.cardsOpened).toHaveLength(3);
	const badges = await d.store.badges.all();
	expect(badges.map((b) => b.id)).toEqual(['first', 'perfect']);
	// Opened again before Continue: the same summary, nothing earned or named a second time.
	const again = viewOf(await started({ ...d, clock: () => '2026-12-06T09:00:00.000Z' }, L6), 'summary').state;
	expect(again.badges).toBeUndefined();
	expect(again.cardsOpened).toBeUndefined();
	expect(await d.store.badges.all()).toEqual(badges);
});

it('lesson: killed between the run save and the best save of its last camera pass, it reopens completed (F-188)', async () => {
	const { d, L6 } = await closedOnPassed();
	const d2 = { ...d, store: createStore() };
	await fiveDone(d2.store);
	await d2.store.run.save(L6, (await d.store.run.get(L6))!);
	const h = await started(d2, L6);
	expect(await d2.store.best.get(L6)).toEqual(await d.store.best.get(L6));
	expect(viewOf(h, 'summary').state.cardsOpened).toHaveLength(3);
});

it('lesson: the best row is saved after each camera answer, before the next screen shows', async () => {
	const d = camDeps([{ kind: 'not-matched', hint: 'light' }, { kind: 'matched' }]);
	const h = await toCameraStep(d);
	const real = d.store;
	const seen: string[] = [];
	d.store = { ...real, best: { ...real.best, save: (id, b) => (seen.push(`${h.view.screen} at best save, signCheckPassed ${b.signCheckPassed}`), real.best.save(id, b)) } };
	await signOnce(h);
	expect(seen).toEqual(['signing at best save, signCheckPassed false']);
	viewOf(h, 'sign-missed');
	await tap(viewOf(h, 'sign-missed').events.onTryAgain);
	expect(seen).toEqual(['signing at best save, signCheckPassed false', 'signing at best save, signCheckPassed true']);
	viewOf(h, 'sign-passed');
	h.stop();
});

it('lesson: the header and the Signing state say camera off once the camera stopped', async () => {
	const track = Object.assign(new EventTarget(), { readyState: 'live' });
	const stream = { getTracks: () => [track] } as unknown as MediaStream;
	const checker: SignChecker = {
		state: 'ready',
		stream,
		onState: () => () => {},
		start: () => Promise.resolve(),
		tryOnce: () => new Promise<TryAnswer>(() => {}),
		stop: vi.fn(),
		cameraOn: () => track.readyState === 'live',
		onCamera: (cb) => (track.addEventListener('ended', cb), () => track.removeEventListener('ended', cb)),
		openLive: () => NO_LIVE
	};
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') }, checker: () => checker });
	const h = await toCameraStep(d);
	expect(viewOf(h, 'camera-permission').state.header).toMatchObject({ part: 2, cameraOff: true });
	await signOnce(h);
	const on = viewOf(h, 'signing').state;
	expect(on.camera).toBe('on');
	expect(on.header.cameraOff).toBe(false);
	track.readyState = 'ended';
	track.dispatchEvent(new Event('ended'));
	const off = viewOf(h, 'signing').state;
	expect(off.camera).toBe('off');
	expect(off.header).toMatchObject({ part: 2, cameraOff: true });
	h.stop();
});

// The run is saved before the best row, and the badges after it: the summary waits for all of them (FR-58, FR-59).
for (const what of ['best', 'badges'] as const)
	it(`lesson: after the last camera pass its screen stays, camera off, until the ${what} save ends`, async () => {
		const d = camDeps([{ kind: 'matched' }]);
		const h = await toCameraStep(d);
		await signOnce(h);
		const { events } = viewOf(h, 'sign-passed');
		const real = d.store;
		let release = () => {};
		const hold = new Promise<void>((r) => (release = r));
		d.store =
			what === 'best'
				? { ...real, best: { ...real.best, save: (id, b) => hold.then(() => real.best.save(id, b)) } }
				: { ...real, badges: { ...real.badges, add: (id, at) => hold.then(() => real.badges.add(id, at)) } };
		await tap(events.onNext);
		expect((await real.run.get(L1))!.state.phase).toBe('done');
		const held = viewOf(h, 'sign-passed');
		expect(held.state).toMatchObject({ camera: 'off', header: { cameraOff: true } }); // FR-54
		await tap(held.events.onNext); // a second tap counts nothing
		await tap(held.events.onSkip);
		await tap(release);
		const { state } = viewOf(h, 'summary');
		expect(state.mastered).toBe(true);
		expect(state.badges).toEqual([badgeWords('first'), badgeWords('perfect')]);
		h.stop();
	});

it('lesson: Continue tapped on the skipped screen while the end is saved shows the summary only with what it opened (FR-59)', async () => {
	const L6 = 'lesson-alphabet-6';
	const d = camDeps([]);
	d.content = { ...d.content, camera: oneSignCameraList(content.lessons.get(L6)!.signs[0]) };
	await fiveDone(d.store);
	const h = await started(d, L6);
	while (h.view.screen === 'intro' || h.view.screen === 'learn') await tap(h.view.screen === 'intro' ? h.view.events.onStart : h.view.events.onNext);
	await quiz(h, d, ALL, L6);
	await tap(viewOf(h, 'quiz-result').events.onGo);
	const real = d.store;
	let release = () => {};
	const hold = new Promise<void>((r) => (release = r));
	const seen: string[] = [];
	let saves = 0;
	d.store = {
		...real,
		run: { ...real.run, save: (id, r) => (seen.push(h.view.screen), real.run.save(id, r)) },
		// The skip saves the best row once itself; the item's end saves it again, and that one waits.
		best: { ...real.best, save: (id, b) => (++saves > 1 ? hold : Promise.resolve()).then(() => real.best.save(id, b)) }
	};
	await tap(viewOf(h, 'camera-permission').events.onSkip);
	expect(seen).toEqual(['camera-permission', 'camera-permission']); // never the summary ahead of the skipped screen
	await tap(viewOf(h, 'skipped').events.onContinue);
	viewOf(h, 'skipped');
	await tap(release);
	expect(viewOf(h, 'summary').state.cardsOpened).toHaveLength(3); // the one tap was enough
	h.stop();
});

it('lesson: a badge that cannot be saved never holds the summary back', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	const { events } = viewOf(h, 'sign-passed');
	d.store = { ...d.store, badges: { ...d.store.badges, add: () => Promise.reject(new Error('full')) } };
	await tap(events.onNext);
	expect(viewOf(h, 'summary').state).toMatchObject({ mastered: true });
	expect(await d.store.best.get(L1)).toMatchObject({ completed: true });
	h.stop();
});

it('lesson: a best row that cannot be saved never holds the summary back', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	const { events } = viewOf(h, 'sign-passed');
	d.store = { ...d.store, best: { ...d.store.best, save: () => Promise.reject(new Error('full')) } };
	await tap(events.onNext);
	expect(viewOf(h, 'summary').state).toMatchObject({ mastered: true });
	expect(await d.store.best.get(L1)).toMatchObject({ completed: true });
	h.stop();
});

it('lesson: an end that cannot be saved opens the camera item again, so Close and Skip for now stay on screen (FR-45)', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	const { events } = viewOf(h, 'sign-passed');
	const real = d.store;
	d.store = { ...real, run: { ...real.run, save: () => Promise.reject(new Error('full')) } };
	await tap(events.onNext);
	expect(h.view.screen).toBe('sign-check-ready');
	d.store = real;
	await tap(viewOf(h, 'sign-check-ready').events.onSkip);
	expect(['skipped', 'summary']).toContain(h.view.screen);
	h.stop();
});

// A lesson left while its end is being saved: its badges are given at once, and its summary names them when it opens again, once.
for (const what of ['run', 'best', 'badges'] as const)
	it(`lesson: closed while the ${what} save of its end waits, it still gives its badges, and its summary names them once (FR-58)`, async () => {
		const d = camDeps([{ kind: 'matched' }]);
		const h = await toCameraStep(d);
		await signOnce(h);
		const { events } = viewOf(h, 'sign-passed');
		const real = d.store;
		let release = () => {};
		const hold = new Promise<void>((r) => (release = r));
		d.store = {
			...real,
			...(what === 'run' && { run: { ...real.run, save: (id, r) => hold.then(() => real.run.save(id, r)) } }),
			...(what === 'best' && { best: { ...real.best, save: (id, b) => hold.then(() => real.best.save(id, b)) } }),
			...(what === 'badges' && { badges: { ...real.badges, add: (id, at) => hold.then(() => real.badges.add(id, at)) } })
		};
		await tap(events.onNext);
		viewOf(h, 'sign-passed').events.onClose();
		h.stop();
		await tap(release);
		const given = await real.badges.all();
		expect(given.map((b) => b.id)).toEqual(['first', 'perfect']); // not only at the next result
		const later = { ...d, store: real, clock: () => '2026-12-06T09:00:00.000Z' };
		expect(viewOf(await started(later), 'summary').state.badges).toEqual([badgeWords('first'), badgeWords('perfect')]);
		expect(viewOf(await started(later), 'summary').state.badges).toBeUndefined();
		expect(await real.badges.all()).toEqual(given);
	});

it('lesson: a tab killed before the badges of its end are saved gives and names them when the lesson opens again, once (FR-58)', async () => {
	const { d, L6 } = await closedOnPassed();
	const real = d.store;
	const dead = { ...d, store: { ...real, badges: { ...real.badges, add: () => new Promise<void>(() => {}) } } };
	const row = (await real.run.get(L6))!;
	await real.run.save(L6, { plan: row.plan, state: { ...row.state, phase: 'done', index: row.plan.steps.length } });
	void createLessonHolder(dead, L6).start(); // never ends
	await tick();
	expect(await real.badges.all()).toEqual([]);
	const { state } = viewOf(await started(d, L6), 'summary');
	expect(state.badges).toEqual([badgeWords('first'), badgeWords('perfect')]);
	expect(viewOf(await started(d, L6), 'summary').state.badges).toBeUndefined();
	expect(await real.badges.all()).toHaveLength(2);
});

it('lesson: closed on the skipped screen, its summary names what it opened when it opens again, once (FR-59)', async () => {
	const L6 = 'lesson-alphabet-6';
	const d = camDeps([]);
	d.content = { ...d.content, camera: oneSignCameraList(content.lessons.get(L6)!.signs[0]) };
	await fiveDone(d.store);
	const h = await started(d, L6);
	while (h.view.screen === 'intro' || h.view.screen === 'learn') await tap(h.view.screen === 'intro' ? h.view.events.onStart : h.view.events.onNext);
	await quiz(h, d, ALL, L6);
	await tap(viewOf(h, 'quiz-result').events.onGo);
	await tap(viewOf(h, 'camera-permission').events.onSkip);
	viewOf(h, 'skipped').events.onClose();
	h.stop();
	const failing = { ...d, store: { ...d.store, best: { ...d.store.best, save: () => Promise.reject(new Error('full')) } } };
	viewOf(await started(failing, L6), 'store-failed'); // an open that fails has not shown it yet
	expect(viewOf(await started(d, L6), 'summary').state.cardsOpened).toHaveLength(3);
	// Seen now: a badge earned elsewhere since then never brings its cards back.
	await d.store.notes.save({ sign: 'sign-a', missed: false, missedAt: null, firstTryPass: true });
	for (let i = 0; i < numbers.badges.cameraProSigns; i++) await d.store.notes.save({ sign: `sign-x${i}`, missed: false, missedAt: null, firstTryPass: true });
	const again = viewOf(await started(d, L6), 'summary').state;
	expect(again.badges).toContainEqual(badgeWords('camera'));
	expect(again.cardsOpened).toBeUndefined();
});

it('lesson: a summary seen before it was closed names nothing when it opens again', async () => {
	const d = camDeps([{ kind: 'matched' }]);
	const h = await toCameraStep(d);
	await signOnce(h);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	const seen = viewOf(h, 'summary');
	expect(seen.state.badges).toHaveLength(2);
	seen.events.onClose();
	h.stop();
	expect(viewOf(await started(d), 'summary').state.badges).toBeUndefined();
});

it('lesson: closed while the best row of its quiz result waits, a lesson with no camera step still gets its best row and its badge', async () => {
	const d = deps();
	const h = await started(d);
	await toQuiz(h);
	await quiz(h, d, ALL.slice(1));
	const real = d.store;
	let release = () => {};
	const hold = new Promise<void>((r) => (release = r));
	d.store = { ...real, best: { ...real.best, save: (id, b) => hold.then(() => real.best.save(id, b)) } };
	await quiz(h, d, [true]);
	h.stop();
	await tap(release);
	expect(await real.best.get(L1)).toMatchObject({ completed: true });
	expect((await real.badges.all()).map((b) => b.id)).toEqual(['perfect']);
	const h2 = await started({ ...d, store: real });
	await tap(viewOf(h2, 'quiz-result').events.onGo);
	expect(viewOf(h2, 'summary').state.badges).toEqual([badgeWords('perfect')]);
});
