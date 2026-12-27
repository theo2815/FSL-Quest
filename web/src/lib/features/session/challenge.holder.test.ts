import { afterEach, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import type { QuizItem } from '#lib/core/quizBuild.ts';
import { emptyCameraList, oneSignCameraList, replayRng, twoSignCameraList } from '#lib/core/testkit.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import { createStandInChecker } from '#lib/signcheck/standin.ts';
import { createChallengeHolder, type ChallengeDeps, type ChallengeHolder, type ChallengeView } from './challenge.holder.svelte.ts';

// The Challenge state holder (S2-23; F-022, F-059, F-010, F-181; FR-31, FR-34, FR-35, FR-48, FR-128, NFR-40) over the
// stand-in content, the real numbers, a store in memory, a fixed clock and a seeded Rng.
const C1 = 'challenge-alphabet-1'; // 15 signs: 10 items
const SHORT = 'challenge-standin-everyday-1'; // 3 signs
const NOW = '2026-12-06T09:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = { ...loadContent('dev'), camera: [...emptyCameraList] };

const tick = () => new Promise((r) => setTimeout(r, 0));
const tap = async (f: () => void) => {
	f();
	await tick();
};

function deps(over: Partial<ChallengeDeps> = {}): ChallengeDeps {
	const nav = { course: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn() };
	return { content, numbers, store: createStore(), clock, rng: replayRng([0, 1, 2, 3]), online: () => true, nav, checker: () => createStandInChecker([]), ...over };
}

async function started(d: ChallengeDeps = deps(), id = C1) {
	const h = createChallengeHolder(d, id);
	await h.start();
	return h;
}

function viewOf<S extends ChallengeView['screen']>(h: ChallengeHolder, screen: S): Extract<ChallengeView, { screen: S }> {
	// The "Nice!" moment (LH-8) holds the signing screen for NICE_MS; its Skip moves on to the passed screen at once.
	if (screen === 'sign-passed' && h.view.screen === 'signing' && h.view.state.nice) h.view.events.onSkip();
	expect(h.view.screen).toBe(screen);
	return h.view as Extract<ChallengeView, { screen: S }>;
}

/** Answers the item on screen, then Next. A wrong Match board pairs each sign with the next sign's meaning. */
async function answer(h: ChallengeHolder, d: ChallengeDeps, right: boolean, id = C1) {
	const r = (await d.store.run.get(id))!;
	const it = r.plan.steps[r.state.index] as QuizItem;
	if (h.view.screen === 'watch-pick') {
		const i = h.view.state.options.findIndex((o) => (o.id === it.sign) === right);
		await tap(() => viewOf(h, 'watch-pick').events.onPick(i));
		return tap(viewOf(h, 'watch-pick').events.onNext);
	}
	const { signs, meanings } = viewOf(h, 'match').state;
	for (let s = 0; s < signs.length; s++) {
		await tap(() => viewOf(h, 'match').events.onPick('sign', s));
		const m = right ? signs[s].id : signs[(s + 1) % signs.length].id;
		await tap(() => viewOf(h, 'match').events.onPick('meaning', meanings.findIndex((x) => x.id === m)));
	}
	await tap(viewOf(h, 'match').events.onNext);
}

/** Start, then `right` items answered right and the rest wrong: the result shows. */
async function play(h: ChallengeHolder, d: ChallengeDeps, right: number, id = C1) {
	const total = viewOf(h, 'start').state.items;
	await tap(viewOf(h, 'start').events.onStart);
	for (let i = 0; i < total; i++) await answer(h, d, i < right, id);
	return viewOf(h, 'result');
}

afterEach(() => setLang('en'));

it('challenge: runs on quiz items alone when the camera list is empty, with Header.noCamera set', async () => {
	const d = deps();
	const { state } = viewOf(await started(d), 'start');
	expect(state.items).toBe(10);
	expect(state.header).toMatchObject({ run: 'challenge', noCamera: true, title: { typed: 'Challenge · A to O' } });
	const h = await started(d);
	await tap(viewOf(h, 'start').events.onStart);
	const r = (await d.store.run.get(C1))!;
	expect(r.plan.steps.every((s) => s.kind === 'watch-pick' || s.kind === 'match')).toBe(true);
});

it('challenge: FR-128 a sign may repeat when the topic is short (a 3-sign topic still builds 8 items)', async () => {
	expect(viewOf(await started(deps(), SHORT), 'start').state.items).toBe(8);
});

it('challenge: FR-34 one camera sign gives no camera item', async () => {
	const d = deps({ content: { ...content, camera: oneSignCameraList('sign-a') } });
	const h = await started(d);
	await tap(viewOf(h, 'start').events.onStart);
	expect((await d.store.run.get(C1))!.plan.steps.some((s) => s.kind === 'camera')).toBe(false);
});

it('challenge: FR-34 two camera signs give one row item at the end', async () => {
	const d = deps({ content: { ...content, camera: [...twoSignCameraList] } });
	const h = await started(d);
	await tap(viewOf(h, 'start').events.onStart);
	expect((await d.store.run.get(C1))!.plan.steps.at(-1)).toEqual({ kind: 'camera', signs: ['sign-a', 'sign-b'] });
});

it('challenge: FR-35 the result is completed at 60% and mastered with no camera item', async () => {
	const d = deps();
	const { state } = await play(await started(d), d, 6);
	expect(state).toMatchObject({ result: 'mastered', quiz: { n: 6, total: 10 }, close: false, points: 60 });
	expect(await d.store.best.get(C1)).toMatchObject({ completed: true, quizPassed: true, quiz: 6 });
});

it('challenge: not completed under 60% says how many it needs', async () => {
	const d = deps();
	const { state } = await play(await started(d), d, 5);
	expect(state).toMatchObject({ result: 'not-completed', quiz: { n: 5, total: 10 }, need: 6, close: true });
	expect((await d.store.best.get(C1))?.completed).toBe(false);
});

it('challenge: a worse replay keeps the best result (FR-31)', async () => {
	const d = deps();
	const h = await started(d);
	await play(h, d, 10);
	await tap(viewOf(h, 'result').events.onTryAgain);
	const { state } = await play(h, d, 6);
	expect(state.points).toBeUndefined();
	expect(await d.store.best.get(C1)).toMatchObject({ quiz: 10, stars: 3, points: 100, completed: true });
});

it('challenge: the run is saved after every answer and resumes at the same item (NFR-40)', async () => {
	const d = deps();
	const h1 = await started(d);
	await tap(viewOf(h1, 'start').events.onStart);
	for (let i = 0; i < 3; i++) await answer(h1, d, true);
	expect((await d.store.run.get(C1))!.state.answers).toHaveLength(3);
	const h2 = await started(d);
	const v = h2.view;
	if (v.screen !== 'watch-pick' && v.screen !== 'match') throw new Error(`no item on screen: ${v.screen}`);
	expect(v.state.count).toEqual({ n: 4, total: 10 });
});

it('challenge: an unknown id gives the missing screen and writes nothing', async () => {
	const d = deps();
	const h = await started(d, 'challenge-nope');
	expect(h.view).toEqual({ screen: 'missing' });
	expect(await d.store.run.latest()).toBeUndefined();
	expect((await d.store.best.all()).size).toBe(0);
});

it('challenge: finishing opens the next stop and says its name', async () => {
	const nav = { course: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn() };
	const d = deps({ nav });
	const h = await started(d);
	const { state, events } = await play(h, d, 8);
	expect(state.opened).toBe(content.lessons.get('lesson-alphabet-4')!.name.en);
	await tap(events.onContinue);
	expect(nav.lesson).toHaveBeenCalledWith('lesson-alphabet-4');
	expect(await d.store.run.get(C1)).toBeUndefined();
	await tap(viewOf(await started(d), 'start').events.onClose);
	expect(nav.course).toHaveBeenCalledWith('alphabet');
});

// S3-13a (F-193, F-191, F-192; FR-34, FR-35, FR-45): the camera item of a Challenge comes after its quiz, before its result.
const matched = () => createStandInChecker([{ kind: 'matched' }, { kind: 'matched' }, { kind: 'matched' }]);
const threeSigns = [...oneSignCameraList('sign-a'), ...oneSignCameraList('sign-b'), ...oneSignCameraList('sign-c')];
const camDeps = (camera = [...twoSignCameraList], over: Partial<ChallengeDeps> = {}) => deps({ content: { ...content, camera }, checker: matched, ...over });

/** Start, then every quiz item, `right` of them right: the screen after the last item, not asserted. */
async function playQuiz(h: ChallengeHolder, d: ChallengeDeps, right: number) {
	const total = viewOf(h, 'start').state.items;
	await tap(viewOf(h, 'start').events.onStart);
	for (let i = 0; i < total; i++) await answer(h, d, i < right);
}

/** Turn on the camera, then pass `signs` signs of the row, one by one. */
async function passSigns(h: ChallengeHolder, signs: number) {
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	for (let k = 0; k < signs; k++) {
		await tap(viewOf(h, 'sign-check-ready').events.onStart);
		await tap(viewOf(h, 'sign-passed').events.onNext);
	}
}

it('challenge: the camera item shows after the last quiz item and before any result', async () => {
	const d = camDeps();
	const h = await started(d);
	const seen: string[] = [];
	const real = d.store;
	d.store = { ...real, best: { ...real.best, save: (id, b) => (seen.push(h.view.screen), real.best.save(id, b)) } };
	await playQuiz(h, d, 10);
	expect(seen.length).toBeGreaterThan(0);
	expect(seen.every((x) => x === 'loading')).toBe(true); // never the result, never the last item again
	expect(h.view.screen).toBe('camera-permission');
	h.stop();
});

it('challenge: after a passed camera item the result counts camera passed 1 and the best row is saved', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 10);
	await passSigns(h, 2);
	expect(viewOf(h, 'result').state).toMatchObject({ result: 'mastered', camera: { passed: 1, skipped: 0, total: 1 } });
	expect(await d.store.best.get(C1)).toMatchObject({ completed: true, signCheckPassed: true });
	h.stop();
});

it('challenge: a quiz under 60 percent shows the result with no camera item', async () => {
	const checker = vi.fn(matched);
	const d = camDeps(undefined, { checker });
	const h = await started(d);
	await playQuiz(h, d, 5);
	expect(viewOf(h, 'result').state).toMatchObject({ result: 'not-completed', camera: { passed: 0, skipped: 0, total: 1 } });
	expect(checker).not.toHaveBeenCalled();
	h.stop();
});

it('challenge: Skip for now on the camera item gives a result with camera skipped 1 and the Challenge completed, not mastered', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 10);
	await tap(viewOf(h, 'camera-permission').events.onSkip);
	await tick();
	expect(viewOf(h, 'result').state).toMatchObject({ result: 'completed', camera: { passed: 0, skipped: 1, total: 1 } });
	expect(await d.store.best.get(C1)).toMatchObject({ completed: true, signCheckPassed: false });
	h.stop();
});

it('challenge: a 3-sign camera item passes only when every sign passes', async () => {
	const d = camDeps(threeSigns);
	const h = await started(d);
	await playQuiz(h, d, 10);
	await passSigns(h, 2);
	expect(h.view.screen).toBe('sign-check-ready');
	expect((await d.store.best.get(C1))?.signCheckPassed).toBe(false);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(viewOf(h, 'result').state).toMatchObject({ result: 'mastered', camera: { passed: 1, skipped: 0, total: 1 } });
	h.stop();
});

it('challenge: Skip for now on sign 2 of 3 skips the whole item', async () => {
	const d = camDeps(threeSigns);
	const h = await started(d);
	await playQuiz(h, d, 10);
	await passSigns(h, 1);
	await tap(viewOf(h, 'sign-check-ready').events.onSkip);
	await tick();
	expect(viewOf(h, 'result').state).toMatchObject({ result: 'completed', camera: { passed: 0, skipped: 1, total: 1 } });
	h.stop();
});

it('challenge: a resumed run at the camera item shows the permission screen again', async () => {
	const d = camDeps();
	const h1 = await started(d);
	await playQuiz(h1, d, 10);
	await passSigns(h1, 1);
	h1.stop();
	const h2 = await started(d);
	expect(h2.view.screen).toBe('camera-permission');
	h2.stop();
});

for (const [signs, list] of [[2, [...twoSignCameraList]], [3, threeSigns]] as const) {
	it(`challenge: FR-34 a sign asked again after a reopen keeps its own pass, so a skip of the last of ${signs} signs is still a skip`, async () => {
		const d = camDeps([...list]);
		const h1 = await started(d);
		await playQuiz(h1, d, 10);
		await passSigns(h1, 1);
		h1.stop();
		const h2 = await started(d); // the item starts again at its first sign
		await passSigns(h2, signs - 1);
		await tap(viewOf(h2, 'sign-check-ready').events.onSkip);
		await tick();
		expect(viewOf(h2, 'result').state).toMatchObject({ result: 'completed', camera: { passed: 0, skipped: 1, total: 1 } });
		expect(await d.store.best.get(C1)).toMatchObject({ completed: true, signCheckPassed: false });
		h2.stop();
	});
}

it('challenge: a reopened camera item still passes when every sign passes', async () => {
	const d = camDeps();
	const h1 = await started(d);
	await playQuiz(h1, d, 10);
	await passSigns(h1, 1);
	h1.stop();
	const h2 = await started(d);
	await passSigns(h2, 2);
	expect(viewOf(h2, 'result').state).toMatchObject({ result: 'mastered', camera: { passed: 1, skipped: 0, total: 1 } });
	h2.stop();
});

it('challenge: a run closed after its last sign passed reopens at its result with its best row saved and the next stop named', async () => {
	const d = camDeps();
	const h1 = await started(d);
	await playQuiz(h1, d, 10);
	await passSigns(h1, 1);
	await tap(viewOf(h1, 'sign-check-ready').events.onStart);
	viewOf(h1, 'sign-passed');
	h1.stop();
	// The tab died before the best row was saved: a fresh store holds only the run.
	const d2 = camDeps();
	await d2.store.run.save(C1, (await d.store.run.get(C1))!);
	const { state } = viewOf(await started(d2), 'result');
	expect(state).toMatchObject({ result: 'mastered', camera: { passed: 1, skipped: 0, total: 1 } });
	expect(state.opened).toBeTruthy();
	expect(await d2.store.best.get(C1)).toMatchObject({ completed: true, signCheckPassed: true });
});

it('challenge: Close on a camera screen stops the camera and goes to the course', async () => {
	const checker = matched();
	const nav = { course: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn() };
	const d = camDeps(undefined, { checker: () => checker, nav });
	const h = await started(d);
	await playQuiz(h, d, 10);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const ready = viewOf(h, 'sign-check-ready');
	expect(checker.stops).toBe(0);
	ready.events.onClose();
	expect(checker.stops).toBe(1);
	expect(nav.course).toHaveBeenCalledWith('alphabet');
});

it('challenge: Try again asks for the camera permission again', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 10);
	await passSigns(h, 2);
	await tap(viewOf(h, 'result').events.onTryAgain);
	await playQuiz(h, d, 10);
	expect(h.view.screen).toBe('camera-permission');
	h.stop();
});

it('challenge: a stored row whose camera item has no sign starts over', async () => {
	const d = camDeps();
	const h1 = await started(d);
	await playQuiz(h1, d, 10);
	h1.stop();
	const row = (await d.store.run.get(C1))!;
	const steps = row.plan.steps.map((s) => (s.kind === 'camera' ? { ...s, signs: [] } : s));
	await d.store.run.save(C1, { plan: { ...row.plan, steps }, state: row.state });
	expect(viewOf(await started(d), 'start').state.items).toBe(10);
});

it('challenge: a failed save at the end of the camera item opens the item again', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 10);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	const real = d.store;
	d.store = { ...real, run: { ...real.run, save: () => Promise.reject(new Error('disk full')) } };
	await tap(viewOf(h, 'sign-passed').events.onNext);
	await tick();
	expect(['camera-permission', 'sign-check-ready', 'checker-loading']).toContain(h.view.screen);
	h.stop();
});

for (const what of ['best row', 'move to the camera item'] as const)
	it(`challenge: when the ${what} cannot be saved after the quiz, the failed card shows, and Try again goes on to the camera item`, async () => {
		const d = camDeps();
		const h = await started(d);
		const real = d.store;
		const full = () => Promise.reject(new Error('disk full'));
		d.store = {
			...real,
			...(what === 'best row'
				? { best: { ...real.best, save: full } }
				: { run: { ...real.run, save: (id, r) => (r.state.phase === 'camera' ? full() : real.run.save(id, r)) } })
		};
		await playQuiz(h, d, 10);
		expect(h.view.screen).toBe('store-failed'); // it has Try again and Home; before, "loading" for good
		await h.start(); // Try again while it still fails: the card again
		expect(h.view.screen).toBe('store-failed');
		d.store = real;
		await h.start();
		expect(await real.best.get(C1)).toMatchObject({ quiz: 10, quizPassed: true });
		await passSigns(h, 2);
		expect(viewOf(h, 'result').state).toMatchObject({ result: 'mastered', quiz: { n: 10, total: 10 }, camera: { passed: 1, total: 1 } });
		h.stop();
	});

// It earns no badge, but its best row opens the next stop: it is saved at once, not only when the Challenge opens again.
it('challenge: closed while the run save of its skipped camera item waits, it still gets its best row', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 10);
	const real = d.store;
	let release = () => {};
	const hold = new Promise<void>((r) => (release = r));
	d.store = { ...real, run: { ...real.run, save: (id, r) => hold.then(() => real.run.save(id, r)) } };
	const { events } = viewOf(h, 'camera-permission');
	await tap(events.onSkip);
	events.onClose();
	h.stop();
	expect(await real.best.get(C1)).toMatchObject({ completed: false });
	await tap(release);
	expect(await real.best.get(C1)).toMatchObject({ completed: true });
});
