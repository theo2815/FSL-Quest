import { afterEach, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import type { QuizItem } from '#lib/core/quizBuild.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { finalQuestPassed } from '#lib/core/finalQuest.ts';
import { emptyCameraList, oneSignCameraList, replayRng } from '#lib/core/testkit.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import { createStandInChecker, type StandInStep } from '#lib/signcheck/standin.ts';
import { createFinalQuestHolder, type FinalQuestDeps, type FinalQuestHolder, type FinalQuestView } from './finalquest.holder.svelte.ts';

// The Final Quest state holder (S2-23; F-022, F-010, F-181; FR-31, FR-37, FR-38, FR-56, FR-58, FR-63, NFR-40) over the
// stand-in content, the real numbers, a store in memory, a fixed clock and a seeded Rng.
const FQ = 'final-alphabet'; // 26 signs: 20 items
const NOW = '2026-12-06T09:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = { ...loadContent('dev'), camera: [...emptyCameraList] };
const PASSED: Best = { quiz: 15, stars: 2, points: 150, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };

const tick = () => new Promise((r) => setTimeout(r, 0));
const tap = async (f: () => void) => {
	f();
	await tick();
};

function deps(over: Partial<FinalQuestDeps> = {}): FinalQuestDeps {
	const nav = { course: vi.fn(), certificate: vi.fn(), practiceRun: vi.fn() };
	return { content, numbers, store: createStore(), clock, rng: replayRng([0, 1, 2, 3]), online: () => true, nav, checker: () => createStandInChecker([]), ...over };
}

async function started(d: FinalQuestDeps = deps(), id = FQ) {
	const h = createFinalQuestHolder(d, id);
	await h.start();
	return h;
}

function viewOf<S extends FinalQuestView['screen']>(h: FinalQuestHolder, screen: S): Extract<FinalQuestView, { screen: S }> {
	// The "Nice!" moment (LH-8) holds the signing screen for NICE_MS; its Skip moves on to the passed screen at once.
	if (screen === 'sign-passed' && h.view.screen === 'signing' && h.view.state.nice) h.view.events.onSkip();
	expect(h.view.screen).toBe(screen);
	return h.view as Extract<FinalQuestView, { screen: S }>;
}

/** Answers the item on screen, then Next. A wrong Match board pairs each sign with the next sign's meaning. */
async function answer(h: FinalQuestHolder, d: FinalQuestDeps, right: boolean, id: string) {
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
async function play(h: FinalQuestHolder, d: FinalQuestDeps, right: number, id = FQ) {
	const total = viewOf(h, 'start').state.items;
	await tap(viewOf(h, 'start').events.onStart);
	for (let i = 0; i < total; i++) await answer(h, d, i < right, id);
	return viewOf(h, 'result');
}

afterEach(() => setLang('en'));

it('final quest: FR-37 passes at 80% and not at 79%', async () => {
	const d = deps();
	const start = viewOf(await started(d), 'start').state;
	expect(start).toMatchObject({ card: 'course.alphabet', items: 20, pass: 16, guest: true, header: { run: 'final', noCamera: true } });
	expect((await play(await started(d), d, 16)).state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	expect((await d.store.best.get(FQ))?.completed).toBe(true);
	const d2 = deps();
	const { state } = await play(await started(d2), d2, 15);
	expect(state).toMatchObject({ passed: false, items: { n: 15, total: 20 }, need: 16 });
	expect((await d2.store.best.get(FQ))?.completed).toBe(false);
});

it('final quest: FR-128 a Match board counts as one item', async () => {
	const d = deps();
	const h = await started(d);
	await tap(viewOf(h, 'start').events.onStart);
	const { plan } = (await d.store.run.get(FQ))!;
	const boards = plan.steps.filter((s) => s.kind === 'match').length;
	expect(boards).toBeGreaterThan(0);
	expect(plan.steps).toHaveLength(20);
	const v = h.view;
	if (v.screen !== 'watch-pick' && v.screen !== 'match') throw new Error(`no item on screen: ${v.screen}`);
	expect(v.state.count.total).toBe(20);
});

it('final quest: FR-58 the last Final Quest earns two badges and both are in the result', async () => {
	const d = deps();
	for (const id of ['final-alphabet', 'final-everyday', 'final-school']) await d.store.best.save(id, PASSED);
	await d.store.badges.add('alpha', '2026-12-01T09:00:00.000Z');
	const { state } = await play(await started(d, 'final-health'), d, 15, 'final-health');
	expect(state.passed).toBe(true);
	expect(state.badges?.map((b) => b.name)).toEqual(['Healthcare Helper', 'Quest Complete']);
	expect((await d.store.badges.all()).map((b) => b.id).sort()).toEqual(['alpha', 'health', 'quest']);
});

it('final quest: a guest result says the certificate needs an account', async () => {
	const nav = { course: vi.fn(), certificate: vi.fn(), practiceRun: vi.fn() };
	const d = deps({ nav });
	const { state, events } = await play(await started(d), d, 20);
	expect(state.guest).toBe(true);
	expect(state.badges?.map((b) => b.name)).toEqual(['Alphabet Master']);
	await tap(events.onCertificate);
	expect(nav.certificate).toHaveBeenCalledWith('alphabet');
});

it('final quest: the result adds points once and a replay adds none (FR-56)', async () => {
	const d = deps();
	const h = await started(d);
	expect((await play(h, d, 18)).state.points).toBe(180);
	await tap(viewOf(h, 'result').events.onTryAgain);
	const { state } = await play(h, d, 18);
	expect(state.points).toBeUndefined();
	expect(state.badges).toBeUndefined();
	expect((await d.store.best.get(FQ))?.points).toBe(180);
});

it('final quest: a stored run of an old version is dropped', async () => {
	const d = deps();
	const h1 = await started(d);
	await tap(viewOf(h1, 'start').events.onStart);
	for (let i = 0; i < 3; i++) await answer(h1, d, true, FQ);
	const row = (await d.store.run.get(FQ))!;
	// The store refuses to write such a row, so it comes back from the database as an older app version left it.
	const real = d.store;
	d.store = { ...real, run: { ...real.run, get: async (id) => (id === FQ ? { plan: row.plan, state: { ...row.state, v: 2 as 1 } } : real.run.get(id)) } };
	const h2 = await started(d);
	await tap(viewOf(h2, 'start').events.onStart);
	const v = h2.view;
	if (v.screen !== 'watch-pick' && v.screen !== 'match') throw new Error(`no item on screen: ${v.screen}`);
	expect(v.state.count.n).toBe(1);
	expect((await real.run.get(FQ))!.state.answers).toHaveLength(0); // the new run, saved over the old row
});

// S3-13a (F-191, F-192, F-193, F-273, F-423, F-426, F-427; FR-38, FR-44, FR-45): the camera items of a Final Quest come
// after its quiz and count as items of its pass mark; a skipped item is not right.
const matched = () => createStandInChecker(Array.from({ length: 5 }, (): StandInStep => ({ kind: 'matched' })));
const missed = () => createStandInChecker(Array.from({ length: 5 }, (): StandInStep => ({ kind: 'not-matched', hint: 'light' })));
const fiveSigns = ['sign-a', 'sign-b', 'sign-c', 'sign-d', 'sign-e'].flatMap(oneSignCameraList);
const camDeps = (camera = oneSignCameraList('sign-a'), over: Partial<FinalQuestDeps> = {}) => deps({ content: { ...content, camera }, checker: matched, ...over });

/** Start, then every quiz item, `right` of them right; gives the quiz items' count. */
async function playQuiz(h: FinalQuestHolder, d: FinalQuestDeps, right: number) {
	await tap(viewOf(h, 'start').events.onStart);
	const quiz = (await d.store.run.get(FQ))!.plan.steps.filter((s) => s.kind !== 'camera').length;
	for (let i = 0; i < quiz; i++) await answer(h, d, i < right, FQ);
	return quiz;
}

/** Plays the camera items to the result: `how` picks the button on each camera screen. */
async function camera(h: FinalQuestHolder, how: 'pass' | 'skip' | 'miss') {
	for (let k = 0; k < 60 && h.view.screen !== 'result'; k++) {
		const v = h.view;
		if (v.screen === 'camera-permission') await tap(how === 'skip' ? v.events.onSkip : v.events.onTurnOn);
		else if (v.screen === 'sign-check-ready') await tap(how === 'skip' ? v.events.onSkip : v.events.onStart);
		else if (v.screen === 'sign-passed' || v.screen === 'item-not-passed') await tap(v.events.onNext);
		else if (v.screen === 'signing' && v.state.nice) await tap(v.events.onSkip); // past the "Nice!" moment (LH-8)
		else if (v.screen === 'sign-missed') await tap(v.events.onTryAgain);
		else await tick();
	}
	return viewOf(h, 'result');
}

it('final: the camera item shows after the last quiz item and before any result', async () => {
	const d = camDeps();
	const h = await started(d);
	expect(viewOf(h, 'start').state.items).toBe(20);
	const seen: string[] = [];
	const real = d.store;
	d.store = { ...real, best: { ...real.best, save: (id, b) => (seen.push(h.view.screen), real.best.save(id, b)) } };
	expect(await playQuiz(h, d, 19)).toBe(19);
	expect(seen.length).toBeGreaterThan(0);
	expect(seen.every((x) => x === 'loading')).toBe(true); // never the result, never the last item again
	expect(h.view.screen).toBe('camera-permission');
	h.stop();
});

it('final: a camera pass counts as a right item in the result and awards Alphabet Master', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 15);
	const { state } = await camera(h, 'pass');
	expect(state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	expect(state.badges?.map((b) => b.name)).toContain('Alphabet Master');
	expect((await d.store.badges.all()).map((b) => b.id)).toContain('alpha');
	h.stop();
});

it('final: Skip for now counts the camera item as not passed (FR-38)', async () => {
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 15);
	const { state } = await camera(h, 'skip');
	expect(state).toMatchObject({ passed: false, items: { n: 15, total: 20 }, skipped: 1 });
	expect((await d.store.badges.all()).map((b) => b.id)).not.toContain('alpha');
	h.stop();
});

it('final: three misses show the item-not-passed screen and then the result', async () => {
	const d = camDeps(undefined, { checker: missed });
	const h = await started(d);
	await playQuiz(h, d, 19);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	for (let k = 0; k < 20 && h.view.screen !== 'item-not-passed'; k++) {
		const v = h.view;
		if (v.screen === 'sign-check-ready') await tap(v.events.onStart);
		else if (v.screen === 'sign-missed') await tap(v.events.onTryAgain);
		else await tick();
	}
	await tap(viewOf(h, 'item-not-passed').events.onNext);
	expect(viewOf(h, 'result').state).toMatchObject({ passed: true, items: { n: 19, total: 20 } });
	h.stop();
});

it('NFR-28 final: a Final Quest with every camera item skipped can still be finished (F-273)', async () => {
	const d = camDeps(fiveSigns);
	const h = await started(d);
	await playQuiz(h, d, 15);
	const { state } = await camera(h, 'skip');
	expect(state.skipped).toBe(5);
	expect(state.passed).toBe(finalQuestPassed(state.items.n, state.items.total, numbers));
	expect(state.items).toEqual({ n: 15, total: 20 });
	h.stop();
});

it('final: Close on a camera screen stops the camera and goes to the course', async () => {
	const checker = matched();
	const nav = { course: vi.fn(), certificate: vi.fn(), practiceRun: vi.fn() };
	const d = camDeps(undefined, { checker: () => checker, nav });
	const h = await started(d);
	await playQuiz(h, d, 19);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const ready = viewOf(h, 'sign-check-ready');
	expect(checker.stops).toBe(0);
	ready.events.onClose();
	expect(checker.stops).toBe(1);
	expect(nav.course).toHaveBeenCalledWith('alphabet');
});

it('final: 15+5 Final Quest fails when all 5 camera items are skipped (15/20 = 75%) and passes at 11/15 quiz + 5/5 camera (16/20 = 80%) earning Alphabet Master', async () => {
	const d1 = camDeps(fiveSigns);
	const h1 = await started(d1);
	expect(await playQuiz(h1, d1, 15)).toBe(15);
	const skipped = (await camera(h1, 'skip')).state;
	expect(skipped).toMatchObject({ passed: false, items: { n: 15, total: 20 }, skipped: 5 });
	expect((await d1.store.best.get(FQ))?.completed).toBe(false);
	expect((await d1.store.badges.all()).map((b) => b.id)).not.toContain('alpha');
	h1.stop();

	const d2 = camDeps(fiveSigns);
	const h2 = await started(d2);
	await playQuiz(h2, d2, 11);
	const passed = (await camera(h2, 'pass')).state;
	expect(passed).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	expect(await d2.store.best.get(FQ)).toMatchObject({ completed: true, signCheckPassed: true });
	expect(passed.badges?.map((b) => b.name)).toContain('Alphabet Master');
	h2.stop();
});

it('final: a run closed after its last sign passed reopens as done with its best row saved', async () => {
	const d = camDeps();
	const h1 = await started(d);
	await playQuiz(h1, d, 15);
	await tap(viewOf(h1, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h1, 'sign-check-ready').events.onStart);
	viewOf(h1, 'sign-passed');
	h1.stop();
	// The tab died before the best row was saved: a fresh store holds only the run.
	const d2 = camDeps();
	await d2.store.run.save(FQ, (await d.store.run.get(FQ))!);
	const h2 = await started(d2);
	expect(viewOf(h2, 'result').state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	expect(await d2.store.best.get(FQ)).toMatchObject({ completed: true, signCheckPassed: true });
	expect((await d2.store.run.get(FQ))!.state.phase).toBe('done');
	expect((await d2.store.badges.all()).map((b) => b.id)).toContain('alpha');
});

it('final: the item-not-passed screen counts the item that was missed', async () => {
	const d = camDeps(['sign-a', 'sign-b'].flatMap(oneSignCameraList), { checker: missed });
	const h = await started(d);
	await playQuiz(h, d, 18);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	for (let k = 0; k < 20 && h.view.screen !== 'item-not-passed'; k++) {
		const v = h.view;
		if (v.screen === 'sign-check-ready') await tap(v.events.onStart);
		else if (v.screen === 'sign-missed') await tap(v.events.onTryAgain);
		else await tick();
	}
	expect(viewOf(h, 'item-not-passed').state.count).toEqual({ n: 1, total: 2 });
	h.stop();
});

it('final: Skip for now tapped while a third miss is being saved leaves the next sign to be asked (FR-44, FR-45)', async () => {
	const d = camDeps(['sign-a', 'sign-b'].flatMap(oneSignCameraList), { checker: missed });
	const h = await started(d);
	await playQuiz(h, d, 18);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	await tap(viewOf(h, 'sign-missed').events.onTryAgain);
	// The run is saved at the next item; the best row waits.
	const real = d.store;
	let release = () => {};
	const hold = new Promise<void>((r) => (release = r));
	d.store = { ...real, best: { ...real.best, save: (id, b) => hold.then(() => real.best.save(id, b)) } };
	await tap(viewOf(h, 'sign-missed').events.onTryAgain);
	const between = (await real.run.get(FQ))!;
	await tap(viewOf(h, 'signing').events.onSkip);
	await tap(release);
	expect(viewOf(h, 'sign-check-ready').state).toMatchObject({ sign: { id: 'sign-b' }, count: { n: 2, total: 2 } });
	const { answers } = (await real.run.get(FQ))!.state;
	expect(answers.slice(18)).toEqual([{ step: 18, right: false, notPassed: true }]);
	// A skip of the sign on screen still counts, once.
	await tap(viewOf(h, 'sign-check-ready').events.onSkip);
	expect(viewOf(h, 'result').state).toMatchObject({ items: { n: 18, total: 20 }, skipped: 1 });
	h.stop();

	// Killed between the two saves: it reopens at the next sign.
	const d2 = camDeps(['sign-a', 'sign-b'].flatMap(oneSignCameraList), { checker: missed });
	await d2.store.run.save(FQ, between);
	const h2 = await started(d2);
	await tap(viewOf(h2, 'camera-permission').events.onTurnOn);
	expect(viewOf(h2, 'sign-check-ready').state.sign.id).toBe('sign-b');
	h2.stop();
});

/** Holds a save of the store back from now on, until `release`. The run is saved before the best row, the badges after it. */
function holdBack(d: FinalQuestDeps, what: 'best' | 'badges') {
	const real = d.store;
	let release = () => {};
	const hold = new Promise<void>((r) => (release = r));
	if (what === 'best') d.store = { ...real, best: { ...real.best, save: (id, b) => hold.then(() => real.best.save(id, b)) } };
	else d.store = { ...real, badges: { ...real.badges, add: (id, at) => hold.then(() => real.badges.add(id, at)) } };
	return release;
}
const phaseOf = async (d: FinalQuestDeps) => (await d.store.run.get(FQ))?.state.phase;

for (const what of ['best', 'badges'] as const) {
	it(`final: FR-58 after the last quiz item the last item stays until its ${what} save ends`, async () => {
		const d = deps();
		const h = await started(d);
		await tap(viewOf(h, 'start').events.onStart);
		for (let i = 0; i < 19; i++) await answer(h, d, true, FQ);
		const last = h.view.screen;
		const release = holdBack(d, what);
		await answer(h, d, true, FQ);
		expect(await phaseOf(d)).toBe('result');
		expect(h.view.screen).toBe(last);
		if (h.view.screen === 'watch-pick' || h.view.screen === 'match') await tap(h.view.events.onNext); // a second tap counts nothing
		await tap(release);
		const { state } = viewOf(h, 'result');
		expect(state).toMatchObject({ items: { n: 20, total: 20 }, points: 200 });
		expect(state.badges?.map((b) => b.name)).toEqual(['Alphabet Master']);
	});

	it(`final: FR-58 after the last camera item its screen stays, camera off, until its ${what} save ends`, async () => {
		const d = camDeps();
		const h = await started(d);
		await playQuiz(h, d, 15);
		await tap(viewOf(h, 'camera-permission').events.onTurnOn);
		await tap(viewOf(h, 'sign-check-ready').events.onStart);
		const { events } = viewOf(h, 'sign-passed');
		const release = holdBack(d, what);
		await tap(events.onNext);
		expect(await phaseOf(d)).toBe('done');
		const held = viewOf(h, 'sign-passed');
		expect(held.state).toMatchObject({ camera: 'off', header: { cameraOff: true }, count: { n: 1, total: 1 } }); // FR-54
		await tap(held.events.onNext); // a second tap counts nothing
		await tap(held.events.onSkip);
		await tap(release);
		const { state } = viewOf(h, 'result');
		expect(state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
		expect(state.skipped).toBeUndefined();
		expect(state.badges?.map((b) => b.name)).toContain('Alphabet Master');
		h.stop();
	});
}

it('final: FR-58 Skip for now and an item not passed keep their screen until the best row is saved', async () => {
	for (const how of ['skip', 'miss'] as const) {
		const d = camDeps(undefined, how === 'miss' ? { checker: missed } : {});
		const h = await started(d);
		await playQuiz(h, d, 17);
		await tap(viewOf(h, 'camera-permission').events.onTurnOn);
		let release = () => {};
		if (how === 'skip') {
			// The skip saves the best row once itself; the item's end saves it again, and that one waits.
			const real = d.store;
			const hold = new Promise<void>((r) => (release = r));
			let saves = 0;
			d.store = { ...real, best: { ...real.best, save: (id, b) => (++saves > 1 ? hold : Promise.resolve()).then(() => real.best.save(id, b)) } };
			await tap(viewOf(h, 'sign-check-ready').events.onSkip);
			viewOf(h, 'sign-check-ready');
		} else {
			await tap(viewOf(h, 'sign-check-ready').events.onStart);
			for (let k = 0; k < 2; k++) await tap(viewOf(h, 'sign-missed').events.onTryAgain);
			release = holdBack(d, 'best');
			await tap(viewOf(h, 'item-not-passed').events.onNext);
			viewOf(h, 'item-not-passed');
		}
		await tap(release);
		const { state } = viewOf(h, 'result');
		expect(state).toMatchObject({ passed: true, items: { n: 17, total: 20 } });
		expect(state.badges?.map((b) => b.name)).toEqual(['Alphabet Master']);
		h.stop();
	}
});

it('final: a badge that cannot be saved never holds the result back, and it is given when the result opens again', async () => {
	const d = camDeps();
	const real = d.store;
	const h = await started(d);
	await playQuiz(h, d, 15);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	const { events } = viewOf(h, 'sign-passed');
	d.store = { ...real, badges: { ...real.badges, add: () => Promise.reject(new Error('full')) } };
	await tap(events.onNext);
	expect(viewOf(h, 'result').state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	h.stop();
	d.store = real;
	expect((await real.best.get(FQ))?.completed).toBe(true);
	expect(viewOf(await started(d), 'result').state.badges?.map((b) => b.name)).toContain('Alphabet Master');
});

it('final: FR-58 a best row that cannot be saved never holds the result back, after the quiz or after a camera item', async () => {
	const refuse = (d: FinalQuestDeps) => (d.store = { ...d.store, best: { ...d.store.best, save: () => Promise.reject(new Error('full')) } });
	const d = camDeps();
	const h = await started(d);
	await playQuiz(h, d, 15);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	const { events } = viewOf(h, 'sign-passed');
	const real = d.store;
	refuse(d);
	await tap(events.onNext);
	expect(viewOf(h, 'result').state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	h.stop();
	d.store = real;
	expect(viewOf(await started(d), 'result').state.badges?.map((b) => b.name)).toContain('Alphabet Master'); // nothing is lost

	// After the quiz the button's own promise rejects, as before; the result still shows.
	const d2 = deps();
	const h2 = await started(d2);
	await tap(viewOf(h2, 'start').events.onStart);
	for (let i = 0; i < 19; i++) await answer(h2, d2, true, FQ);
	const quiet = () => {};
	process.on('unhandledRejection', quiet);
	const others = process.listeners('unhandledRejection').filter((l) => l !== quiet);
	others.forEach((l) => process.off('unhandledRejection', l));
	refuse(d2);
	await answer(h2, d2, true, FQ);
	others.forEach((l) => process.on('unhandledRejection', l));
	process.off('unhandledRejection', quiet);
	expect(viewOf(h2, 'result').state.items).toEqual({ n: 20, total: 20 });
});

it('final: a camera item in the middle keeps its screen while its end is saved, then the next sign is asked', async () => {
	const d = camDeps(['sign-a', 'sign-b'].flatMap(oneSignCameraList));
	const h = await started(d);
	await playQuiz(h, d, 18);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	const { events } = viewOf(h, 'sign-passed');
	const release = holdBack(d, 'best');
	await tap(events.onNext);
	expect(viewOf(h, 'sign-passed').state).toMatchObject({ sign: { id: 'sign-a' }, count: { n: 1, total: 2 } });
	await tap(release);
	expect(viewOf(h, 'sign-check-ready').state).toMatchObject({ sign: { id: 'sign-b' }, count: { n: 2, total: 2 } });
	h.stop();
});

for (const what of ['best row', 'badge', 'move to the camera item'] as const)
	it(`final: when the ${what} cannot be saved after the quiz, the failed card shows, and Try again goes on to the camera item`, async () => {
		const d = camDeps();
		const h = await started(d);
		const real = d.store;
		const full = () => Promise.reject(new Error('disk full'));
		d.store = {
			...real,
			...(what === 'best row' && { best: { ...real.best, save: full } }),
			...(what === 'badge' && { badges: { ...real.badges, add: full } }),
			...(what === 'move to the camera item' && { run: { ...real.run, save: (id, r) => (r.state.phase === 'camera' ? full() : real.run.save(id, r)) } })
		};
		await playQuiz(h, d, 19);
		expect(h.view.screen).toBe('store-failed'); // it has Try again and Home; before, "loading" for good
		d.store = real;
		await h.start();
		expect(await real.best.get(FQ)).toMatchObject({ quiz: 19 });
		viewOf(h, 'camera-permission');
		const { state } = await camera(h, 'pass');
		expect(state).toMatchObject({ passed: true, items: { n: 20, total: 20 } });
		expect((await real.badges.all()).map((b) => b.id)).toContain('alpha');
		h.stop();
	});

// A Final Quest left while its end is being saved: its best row and badges are saved at once, not only when it opens again.
for (const what of ['run', 'best', 'badges'] as const)
	it(`final: closed while the ${what} save of its end waits, it still gets its best row and badges, and the result names them (FR-58)`, async () => {
		const d = camDeps();
		const h = await started(d);
		await playQuiz(h, d, 15);
		await tap(viewOf(h, 'camera-permission').events.onTurnOn);
		await tap(viewOf(h, 'sign-check-ready').events.onStart);
		const { events } = viewOf(h, 'sign-passed');
		const real = d.store;
		let release = () => {};
		if (what === 'run') {
			const hold = new Promise<void>((r) => (release = r));
			d.store = { ...real, run: { ...real.run, save: (id, r) => hold.then(() => real.run.save(id, r)) } };
		} else release = holdBack(d, what);
		await tap(events.onNext);
		viewOf(h, 'sign-passed').events.onClose();
		h.stop();
		await tap(release);
		expect(await real.best.get(FQ)).toMatchObject({ completed: true });
		const given = await real.badges.all();
		expect(given.map((b) => b.id)).toContain('alpha');
		const later = { ...d, store: real, clock: () => '2027-01-01T09:00:00.000Z' };
		expect(viewOf(await started(later), 'result').state.badges?.map((b) => b.name)).toContain('Alphabet Master');
		expect(await real.badges.all()).toEqual(given);
	});
