import { expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import { lessonStatus } from '#lib/core/rules/lessonStatus.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { oneSignCameraList, replayRng } from '#lib/core/testkit.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import type { TryAnswer } from '#lib/signcheck/index.ts';
import { createStandInChecker } from '#lib/signcheck/standin.ts';
import { createSignCheckLaterHolder, type SignCheckLaterDeps, type SignCheckLaterHolder, type SignCheckLaterView } from './signcheck.holder.svelte.ts';

// Sign Check later (S3-14a; FR-134, FR-32, FR-44, FR-45; F-198, F-199, F-268, F-191): the camera-only run of a lesson
// over the real Lesson 1 content, the real numbers and a store in memory.
const L1 = 'lesson-alphabet-1';
const NOW = '2026-12-05T09:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = {
	...loadContent('dev'),
	camera: oneSignCameraList('sign-a')
};
const quizPassed: Best = {
	quiz: 5,
	stars: 2,
	points: 40,
	completed: true,
	quizPassed: true,
	signCheckPassed: false,
	passedAt: NOW
};

const tick = () => new Promise((r) => setTimeout(r, 0));
const tap = async (f: () => void) => {
	f();
	await tick();
};

/** The deps, with the nav's two mocks also kept as plain fields for the checks. */
function deps(script: TryAnswer[] = [{ kind: 'matched' }], over: Partial<SignCheckLaterDeps> = {}) {
	const course = vi.fn();
	const home = vi.fn();
	return {
		course,
		home,
		content,
		numbers,
		store: createStore(),
		clock,
		rng: replayRng([0]),
		online: () => true,
		checker: () => createStandInChecker(script),
		nav: { course, home },
		...over
	};
}

async function started(d: SignCheckLaterDeps, best: Best | null = quizPassed, id = L1) {
	if (best) await d.store.best.save(id, best);
	const h = createSignCheckLaterHolder(d, id);
	await h.start();
	return h;
}

function viewOf<S extends SignCheckLaterView['screen']>(h: SignCheckLaterHolder, screen: S): Extract<SignCheckLaterView, { screen: S }> {
	// The "Nice!" moment (LH-8) holds the signing screen for NICE_MS; its Skip moves on to the passed screen at once.
	if (screen === 'sign-passed' && h.view.screen === 'signing' && h.view.state.nice) h.view.events.onSkip();
	expect(h.view.screen).toBe(screen);
	return h.view as Extract<SignCheckLaterView, { screen: S }>;
}

/** From the camera permission to the first try's answer. */
async function signOnce(h: SignCheckLaterHolder) {
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onStart);
}

const status = (b: Best | undefined) =>
	lessonStatus({
		locked: false,
		started: true,
		quizPassed: !!b?.quizPassed,
		completed: !!b?.completed,
		signCheckPassed: !!b?.signCheckPassed,
		cameraSigns: 1
	});

it('signcheck: the plan has only camera steps, one for each camera sign of the lesson', async () => {
	const d = deps(undefined, {
		content: {
			...content,
			camera: [
				{ sign: 'sign-a', state: 'draft' },
				{ sign: 'sign-b', state: 'draft' }
			]
		}
	});
	const h = await started(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	const ready = viewOf(h, 'sign-check-ready').state;
	expect(ready.sign.id).toBe('sign-a');
	expect(ready.count).toEqual({ n: 1, total: 2 });
	expect(ready.header.part).toBe(2);
	h.stop();
});

it('signcheck: a lesson whose quiz is not passed goes home and writes nothing', async () => {
	const checker = vi.fn(() => createStandInChecker([]));
	const d = deps(undefined, { checker });
	const h = await started(d, null);
	expect(d.home).toHaveBeenCalledWith(true);
	expect(h.view.screen).toBe('loading');
	expect(await d.store.best.all()).toEqual(new Map());
	expect(await d.store.run.get(L1)).toBeUndefined();
	expect(checker).not.toHaveBeenCalled();
	const d2 = deps(undefined, { checker });
	await started(d2, {
		...quizPassed,
		quizPassed: false,
		completed: false,
		passedAt: null
	});
	expect(d2.home).toHaveBeenCalledWith(true);
	expect(await d2.store.best.get(L1)).toMatchObject({
		quizPassed: false,
		signCheckPassed: false
	});
	expect(checker).not.toHaveBeenCalled();
});

it('signcheck: a lesson whose Sign Check is passed goes home and writes nothing', async () => {
	const d = deps();
	const row = { ...quizPassed, signCheckPassed: true };
	const h = await started(d, row);
	expect(d.home).toHaveBeenCalledWith(true);
	expect(h.view.screen).toBe('loading');
	expect(await d.store.best.get(L1)).toEqual(row);
	expect(await d.store.notes.all()).toEqual([]);
});

it('signcheck: FR-134 a pass saves signCheckPassed and the lesson reads mastered', async () => {
	const d = deps();
	expect(status(quizPassed)).toBe('completed');
	const h = await started(d);
	await signOnce(h);
	const best = await d.store.best.get(L1);
	expect(best?.signCheckPassed).toBe(true);
	expect(status(best)).toBe('mastered');
	h.stop();
});

it('signcheck: after the last sign the course map opens', async () => {
	const d = deps();
	const h = await started(d);
	await signOnce(h);
	expect(d.course).not.toHaveBeenCalled();
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(d.course).toHaveBeenCalledWith('alphabet');
	h.stop();
	// A save that fails as the last item ends still leaves the run: no screen is left without a way out.
	const d2 = deps();
	const h2 = await started(d2);
	await signOnce(h2);
	d2.store = { ...d2.store, best: { ...d2.store.best, save: () => Promise.reject(new Error('quota')) } };
	await tap(viewOf(h2, 'sign-passed').events.onNext);
	expect(d2.course).toHaveBeenCalledWith('alphabet');
	h2.stop();
});

it('signcheck: a pass lowers neither the stars, the points nor quizPassed of the best row', async () => {
	const d = deps();
	const h = await started(d);
	await signOnce(h);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(await d.store.best.get(L1)).toEqual({
		...quizPassed,
		signCheckPassed: true
	});
	h.stop();
});

it('signcheck: Skip for now leaves the best row as it was', async () => {
	const d = deps();
	const h = await started(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	await tap(viewOf(h, 'sign-check-ready').events.onSkip);
	expect(await d.store.best.get(L1)).toEqual(quizPassed);
	expect(d.course).toHaveBeenCalledWith('alphabet');
	h.stop();
});

it('signcheck: the run is never saved', async () => {
	const d = deps();
	const h = await started(d);
	await signOnce(h);
	await tap(viewOf(h, 'sign-passed').events.onNext);
	expect(await d.store.run.get(L1)).toBeUndefined();
	expect(await d.store.run.latest()).toBeUndefined();
	h.stop();
});

it('signcheck: Close stops the camera and goes to the course', async () => {
	const checker = createStandInChecker([{ kind: 'matched' }]);
	const d = deps(undefined, { checker: () => checker });
	const h = await started(d);
	await tap(viewOf(h, 'camera-permission').events.onTurnOn);
	expect(checker.stops).toBe(0);
	viewOf(h, 'sign-check-ready').events.onClose();
	expect(checker.stops).toBe(1);
	expect(d.course).toHaveBeenCalledWith('alphabet');
	expect(await d.store.best.get(L1)).toEqual(quizPassed);
	h.stop();
});

it('signcheck: an unknown lesson shows missing and writes nothing', async () => {
	const d = deps();
	const h = await started(d, null, 'lesson-nope');
	expect(h.view.screen).toBe('missing');
	expect(d.home).not.toHaveBeenCalled();
	expect(await d.store.best.all()).toEqual(new Map());
});

it('signcheck: a first-try camera pass writes the note like a lesson does', async () => {
	const d = deps();
	const h = await started(d);
	await signOnce(h);
	expect((await d.store.notes.all()).find((x) => x.sign === 'sign-a')).toEqual({
		sign: 'sign-a',
		missed: false,
		missedAt: null,
		firstTryPass: true
	});
	h.stop();
});
