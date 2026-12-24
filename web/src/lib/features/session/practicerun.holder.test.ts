import { afterEach, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import { mistakeSet } from '#lib/core/notes.ts';
import type { PracticeKind } from '#lib/core/practice.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { emptyCameraList, oneSignCameraList, replayRng, twoSignCameraList } from '#lib/core/testkit.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore, type Store } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import { createStandInChecker } from '#lib/signcheck/standin.ts';
import { createPracticeRunHolder, type PracticeRunDeps, type PracticeRunHolder, type PracticeRunView } from './practicerun.holder.svelte.ts';

// The practice run holder (S2-25; F-037, F-048, F-183; FR-67, FR-68, FR-69) over the stand-in content, the real numbers,
// a store in memory, a fixed clock and an Rng that always gives 0: each question's right answer is then its first option.
const NOW = '2026-12-06T09:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = { ...loadContent('dev'), camera: [...emptyCameraList] };
const L1 = content.lessons.get('lesson-alphabet-1')!.signs;
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };

const tick = () => new Promise((r) => setTimeout(r, 0));
const tap = async (f: () => void) => {
	f();
	await tick();
};

function deps(store: Store = createStore()) {
	return {
		content,
		numbers,
		store,
		clock,
		rng: replayRng([0]),
		online: () => true,
		nav: { practice: vi.fn() },
		checker: () => createStandInChecker([])
	} satisfies PracticeRunDeps;
}

async function started(d: PracticeRunDeps, kind: PracticeKind, lesson?: string) {
	const h = createPracticeRunHolder(d, kind, lesson);
	await h.start();
	return h;
}

function viewOf<S extends PracticeRunView['screen']>(h: PracticeRunHolder, screen: S): Extract<PracticeRunView, { screen: S }> {
	// The "Nice!" moment (LH-8) holds the signing screen for NICE_MS; its Skip moves on to the passed screen at once.
	if (screen === 'sign-passed' && h.view.screen === 'signing' && h.view.state.nice) h.view.events.onSkip();
	expect(h.view.screen).toBe(screen);
	return h.view as Extract<PracticeRunView, { screen: S }>;
}

/** Answers every question, right or wrong as `right` says for each, until the end. */
async function play(h: PracticeRunHolder, right: (i: number) => boolean) {
	for (let i = 0; h.view.screen === 'watch-pick'; i++) {
		await tap(() => viewOf(h, 'watch-pick').events.onPick(right(i) ? 0 : 1));
		expect(viewOf(h, 'watch-pick').state.result?.right).toBe(right(i));
		await tap(viewOf(h, 'watch-pick').events.onNext);
	}
}

const missed = (store: Store) => store.notes.all().then((notes) => mistakeSet(notes, numbers));

afterEach(() => setLang('en'));

it('practice never writes a best result: stars, points and mastery stay (FR-69)', async () => {
	const store = createStore();
	await store.best.save('lesson-alphabet-1', done);
	const before = await store.best.all();
	const save = vi.fn();
	const guarded: Store = { ...store, best: { ...store.best, save: async (...a) => (save(...a), Promise.reject(new Error('practice wrote a best row'))) } };
	const d = deps(guarded);
	await play(await started(d, 'shuffle'), () => true);
	await play(await started(d, 'lesson', 'lesson-alphabet-1'), () => false);
	await play(await started(d, 'mistakes'), () => true);
	expect(save).not.toHaveBeenCalled();
	expect(await store.best.all()).toEqual(before);
	// A locked lesson's replay goes back to the list and writes nothing.
	const notes = vi.spyOn(store.notes, 'save');
	const locked = deps(guarded);
	expect((await started(locked, 'lesson', 'lesson-alphabet-3')).view.screen).toBe('loading');
	expect(locked.nav.practice).toHaveBeenCalledWith(true);
	expect(notes).not.toHaveBeenCalled();
});

it('practice gives no points for mistakes or shuffle (FR-69)', async () => {
	const d = deps();
	await d.store.notes.save({ sign: L1[0], missed: true, missedAt: NOW, firstTryPass: false });
	for (const kind of ['mistakes', 'shuffle'] as const) {
		const h = await started(d, kind);
		await play(h, () => true);
		expect(viewOf(h, 'end').state.passed).toBeUndefined();
	}
	expect((await d.store.best.all()).size).toBe(0);
});

it('a wrong answer in practice adds the sign to the mistakes (FR-67)', async () => {
	const d = deps();
	await play(await started(d, 'shuffle'), (i) => i !== 0);
	expect(await missed(d.store)).toEqual([L1[0]]);
});

it('a right answer anywhere takes the sign out of the mistakes, practice included (FR-67)', async () => {
	const d = deps();
	await d.store.notes.save({ sign: L1[2], missed: true, missedAt: NOW, firstTryPass: false });
	await d.store.notes.save({ sign: 'no-such-sign', missed: true, missedAt: NOW, firstTryPass: false }); // counts nowhere
	const h = await started(d, 'mistakes');
	expect(viewOf(h, 'watch-pick').state.count).toEqual({ n: 1, total: 1 });
	await play(h, () => true);
	expect(await missed(d.store)).toEqual(['no-such-sign']); // the unknown row stays stored and is counted nowhere
	expect(viewOf(h, 'end').state.practice).toEqual({ cleared: 1, left: 0 });
});

it('shuffle uses signs of unlocked lessons only (FR-68)', async () => {
	const d = deps();
	const h = await started(d, 'shuffle');
	expect(viewOf(h, 'watch-pick').state.count.total).toBe(numbers.practice.setSize);
	await play(h, () => false); // every sign asked joins the mistakes
	expect([...(await missed(d.store))].sort()).toEqual([...L1].sort());
});

it('Review my mistakes with no mistakes shows the empty state', async () => {
	const d = deps();
	await d.store.notes.save({ sign: 'no-such-sign', missed: true, missedAt: NOW, firstTryPass: false }); // a stored row the content lacks
	const h = await started(d, 'mistakes');
	expect(h.view.screen).toBe('empty');
});

it('the last item ends on the practice end state and Back to Practice returns to the list', async () => {
	const d = deps();
	const h = await started(d, 'shuffle');
	await play(h, (i) => i < 3);
	const end = viewOf(h, 'end');
	expect(end.state).toMatchObject({ right: 3, total: 5, practice: { cleared: 0, left: 2 } });
	end.events.onPracticeList?.();
	expect(d.nav.practice).toHaveBeenCalledExactlyOnceWith(true);
});

// S3-13b (F-197, F-191, F-192; FR-66, FR-67, FR-69): a practice set plays its camera item after its questions.
const camContent: Content = { ...content, camera: oneSignCameraList('sign-a') };
const matched = () => createStandInChecker([{ kind: 'matched' }]);

/** The replay of Lesson 1 (a practice set of its five signs) with the one-sign camera list, all questions right. */
async function replayToCamera(d: PracticeRunDeps) {
	await d.store.best.save('lesson-alphabet-1', done);
	const h = await started(d, 'lesson', 'lesson-alphabet-1');
	await play(h, () => true);
	return h;
}

it('practice: the camera item shows after the last question and the end shows after it', async () => {
	const d = { ...deps(), content: camContent, checker: matched };
	const h = await replayToCamera(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(viewOf(h, 'end').state).toMatchObject({ right: 5, total: 5 });
	h.stop();
});

it('practice: Skip for now on the camera item still reaches the end', async () => {
	const d = { ...deps(), content: camContent, checker: matched };
	const h = await replayToCamera(d);
	await tap(viewOf(h, 'camera-permission').events.onSkip);
	expect(viewOf(h, 'end').state).toMatchObject({ right: 5, total: 5 });
	h.stop();
});

it('practice: a camera pass writes first-try-pass and a camera miss joins the mistakes', async () => {
	const d = { ...deps(), content: camContent, checker: matched };
	const h = await replayToCamera(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	expect((await d.store.notes.all()).find((x) => x.sign === 'sign-a')).toMatchObject({ firstTryPass: true, missed: false });
	h.stop();

	const m = { ...deps(), content: camContent, checker: () => createStandInChecker([{ kind: 'not-matched', hint: 'light' }]) };
	const h2 = await replayToCamera(m);
	await tap(viewOf(h2, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h2, 'sign-check-ready').events.onStart);
	expect(h2.view.screen).toBe('sign-missed');
	expect(await missed(m.store)).toEqual(['sign-a']);
	await tap(viewOf(h2, 'sign-missed').events.onSkip);
	expect(viewOf(h2, 'end').state.practice).toEqual({ cleared: 0, left: 1 });
	h2.stop();
});

it('practice: a camera pass writes no best row and no saved run', async () => {
	const store = createStore();
	await store.best.save('lesson-alphabet-1', done);
	const before = await store.best.all();
	const wrote = vi.fn();
	const refuse = (what: string) => async (...a: unknown[]) => (wrote(what, ...a), Promise.reject(new Error(`practice wrote ${what}`)));
	const guarded: Store = { ...store, best: { ...store.best, save: refuse('a best row') }, run: { ...store.run, save: refuse('a saved run') } };
	const h = await started({ ...deps(guarded), content: camContent, checker: matched }, 'lesson', 'lesson-alphabet-1');
	await play(h, () => true);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(h.view.screen).toBe('end');
	expect(wrote).not.toHaveBeenCalled();
	expect(await store.best.all()).toEqual(before);
	expect(await store.run.get('lesson')).toBeUndefined();
	h.stop();
});

it('practice: Close on a camera screen stops the camera and goes back to Practice', async () => {
	const checker = createStandInChecker([{ kind: 'matched' }]);
	const d = { ...deps(), content: camContent, checker: () => checker };
	const h = await replayToCamera(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const ready = viewOf(h, 'sign-check-ready');
	expect(checker.stops).toBe(0);
	ready.events.onClose();
	expect(checker.stops).toBe(1);
	expect(d.nav.practice).toHaveBeenCalledExactlyOnceWith(true);
	h.stop();
});

it('practice: with the camera list empty the set ends at the last question as before', async () => {
	const d = deps();
	const h = await replayToCamera(d);
	expect(viewOf(h, 'end').state).toMatchObject({ right: 5, total: 5, practice: { cleared: 0, left: 0 } });
	expect(viewOf(h, 'end').state.header.noCamera).toBe(true);
});

it('practice: a failed read at the end of the camera item opens the item again, with Skip for now', async () => {
	const store = createStore();
	let fail = false;
	const flaky: Store = { ...store, notes: { ...store.notes, all: () => (fail ? Promise.reject(new Error('read failed')) : store.notes.all()) } };
	const d = { ...deps(flaky), content: camContent, checker: () => createStandInChecker([{ kind: 'matched' }, { kind: 'matched' }]) };
	const h = await replayToCamera(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
	fail = true;
	await tap(viewOf(h, 'sign-passed').events.onNext);
	await tick();
	expect(['camera-permission', 'sign-check-ready', 'checker-loading']).toContain(h.view.screen);
	fail = false;
	h.stop();
});

it('practice: Skip for now tapped while a miss is being saved stands, and the end counts the miss (FR-45, FR-67)', async () => {
	const store = createStore();
	let hold: Promise<void> | undefined; // the next notes read, the first step of saving a miss, waits for it
	const all = async () => {
		const wait = hold;
		hold = undefined;
		await wait;
		return store.notes.all();
	};
	const twoSigns: Content = { ...content, camera: [...twoSignCameraList] };
	const checker = () => createStandInChecker([{ kind: 'not-matched', hint: 'light' }]);
	const h = await replayToCamera({ ...deps({ ...store, notes: { ...store.notes, all } }), content: twoSigns, checker });
	const missThenSkip = async () => {
		let release = () => {};
		hold = new Promise((r) => (release = r));
		await tap(viewOf(h, 'sign-check-ready').events.onStart);
		await tap(viewOf(h, 'signing').events.onSkip);
		await tap(release);
	};
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await missThenSkip();
	expect(viewOf(h, 'sign-check-ready').state).toMatchObject({ sign: { id: 'sign-b' }, count: { n: 2, total: 2 } });
	await missThenSkip();
	expect(viewOf(h, 'end').state.practice).toEqual({ cleared: 0, left: 2 });
	h.stop();
});
