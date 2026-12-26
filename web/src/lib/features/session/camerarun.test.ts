import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import { assemblePlan, type Activity, type Plan } from '#lib/core/engine/plan.ts';
import type { RunState } from '#lib/core/engine/state.ts';
import { startRun } from '#lib/core/engine/step.ts';
import type { SignId } from '#lib/core/ids.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import {
	CheckerError,
	createWebChecker,
	NO_LIVE,
	type CantSeeReason,
	type CheckerFailure,
	type LiveCue,
	type LiveFeed,
	type SignChecker,
	type TryAnswer
} from '#lib/signcheck/index.ts';
import { createStandInChecker, type StandInStep } from '#lib/signcheck/standin.ts';
import {
	afterOutcome,
	cameraView,
	createCameraRun,
	isCameraView,
	NICE_MS,
	SKIP_TWICE_MS,
	outcomeNote,
	type CameraOutcome,
	type CameraRun
} from './camerarun.ts';
import type { Header } from './main.ts';

const NOW = '2026-12-09T10:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = loadContent('dev');
const header: Header = { title: { typed: 'Lesson 1 · A to E' }, part: 2, offline: false, backup: 'on-phone' };

let docTarget: EventTarget & { visibilityState: string };
let winTarget: EventTarget;

beforeEach(() => {
	vi.useFakeTimers();
	docTarget = Object.assign(new EventTarget(), { visibilityState: 'visible' });
	winTarget = new EventTarget();
	vi.stubGlobal('document', docTarget);
	vi.stubGlobal('addEventListener', winTarget.addEventListener.bind(winTarget));
	vi.stubGlobal('removeEventListener', winTarget.removeEventListener.bind(winTarget));
});

afterEach(() => {
	vi.useRealTimers();
	vi.unstubAllGlobals();
	setLang('en');
});

const flush = async () => {
	await vi.advanceTimersByTimeAsync(0);
};

function makeRun(
	script: StandInStep[],
	opts: {
		activity?: Activity;
		failStart?: CheckerFailure;
		loadMs?: number;
		factory?: () => SignChecker;
		onOutcome?: (o: CameraOutcome) => Promise<void>;
	} = {}
) {
	const outcomes: CameraOutcome[] = [];
	const checkers: ReturnType<typeof createStandInChecker>[] = [];
	const onOutcome =
		opts.onOutcome ??
		((o: CameraOutcome) => {
			outcomes.push(o);
			return Promise.resolve();
		});
	const checker =
		opts.factory ??
		(() => {
			const c = createStandInChecker(script, { failStart: opts.failStart, loadMs: opts.loadMs });
			checkers.push(c);
			return c;
		});
	const run = createCameraRun({ checker, numbers, clock, activity: opts.activity ?? 'lesson', onOutcome });
	return { run, outcomes, checkers };
}

/** What a checker with a camera on this made-up track tells the run (FR-54). */
const cameraOf = (track: EventTarget & { readyState: string }): Pick<SignChecker, 'cameraOn' | 'onCamera'> => ({
	cameraOn: () => track.readyState === 'live',
	onCamera(cb) {
		track.addEventListener('ended', cb);
		return () => track.removeEventListener('ended', cb);
	}
});

function makePlan(activity: Activity, camera: string[] = ['sign-a']): { plan: Plan; state: RunState } {
	const plan = assemblePlan({
		activity,
		id: activity === 'final' ? 'final-alphabet' : 'lesson-alphabet-1',
		intro: false,
		signs: camera,
		quizItems: [],
		camera: new Set(camera)
	});
	const index = plan.steps.findIndex((s) => s.kind === 'camera');
	return { plan, state: { ...startRun(plan, NOW), index, phase: 'camera' } };
}

it('FR-46 camerarun: begin shows the permission screen the first time and starts no checker', () => {
	const factory = vi.fn(() => createStandInChecker([]));
	const { run } = makeRun([], { factory });
	run.begin(['sign-a']);
	expect(run.screen).toEqual({ kind: 'permission' });
	expect(run.cameraOn).toBe(false);
	expect(factory).not.toHaveBeenCalled();
});

it('camerarun: allow starts the checker, shows loading and then ready for the first sign', async () => {
	const { run, checkers } = makeRun([{ kind: 'matched' }], { loadMs: 200 });
	run.begin(['sign-a']);
	run.allow();
	expect(run.screen).toEqual({ kind: 'loading' });
	expect(run.cameraOn).toBe(false);
	expect(checkers.length).toBe(1);
	expect(checkers[0].starts).toBe(1);
	await vi.advanceTimersByTimeAsync(200);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
	expect(run.cameraOn).toBe(true);
	checkers[0].handsSeen(true);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: true });
	checkers[0].handsSeen(false);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
});

it('camerarun: the second item of a run skips the permission screen', async () => {
	const { run, checkers } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a']);
	expect(run.screen).toEqual({ kind: 'permission' });
	run.allow();
	await flush();
	run.startTry();
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	run.next();
	await flush();
	expect(run.screen).toBeNull();
	run.begin(['sign-b']);
	expect(run.screen).toEqual({ kind: 'loading' });
	await flush();
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
	expect(checkers.length).toBe(2);
	expect(checkers[1].starts).toBe(1);
});

it('camerarun: a start that fails with refused, missing, in-use or blocked shows the problem screen', async () => {
	for (const failStart of ['refused', 'missing', 'in-use', 'blocked'] as const) {
		const { run, checkers } = makeRun([], { failStart });
		run.begin(['sign-a']);
		run.allow();
		await flush();
		expect(run.screen).toEqual({ kind: 'problem', problem: failStart });
		expect(run.cameraOn).toBe(false);
		expect(checkers[0].stops).toBe(1);
	}
});

it('camerarun: a start that fails with load, too-old or stopped shows loading with that failure', async () => {
	for (const failStart of ['load', 'too-old', 'stopped'] as const) {
		const { run, checkers } = makeRun([], { failStart });
		run.begin(['sign-a']);
		run.allow();
		await flush();
		expect(run.screen).toEqual({ kind: 'loading', failed: failStart });
		expect(run.cameraOn).toBe(false);
		expect(checkers[0].stops).toBe(1);
		run.tryAgain();
		if (failStart === 'too-old') {
			expect(checkers.length).toBe(1);
			expect(run.screen).toEqual({ kind: 'loading', failed: 'too-old' });
		} else {
			expect(checkers.length).toBe(2);
		}
		run.stop();
	}
	// Untrusted/unknown CheckerError failure and malformed TryAnswer fall back safely without throwing.
	const badStart = makeRun([], {
		factory: () => ({
			state: 'loading',
			stream: null,
			onState: () => () => {},
			start: () => Promise.reject(new CheckerError('constructor' as CheckerFailure)),
			tryOnce: () => Promise.reject(new CheckerError('stopped')),
			stop: () => {},
			openLive: () => NO_LIVE
		})
	});
	badStart.run.begin(['sign-a']);
	badStart.run.allow();
	await flush();
	expect(badStart.run.screen).toEqual({ kind: 'loading', failed: 'load' });
	const badTry = makeRun([], {
		factory: () => ({
			state: 'ready',
			stream: null,
			onState: () => () => {},
			start: () => Promise.resolve(),
			tryOnce: () => Promise.resolve({ kind: 'not-matched', hint: 'constructor' } as unknown as TryAnswer),
			stop: () => {},
			openLive: () => NO_LIVE
		})
	});
	badTry.run.begin(['sign-a']);
	badTry.run.allow();
	await flush();
	badTry.run.startTry();
	await flush();
	expect(badTry.run.screen).toEqual({ kind: 'loading', failed: 'stopped' });
});

it('camerarun: a start slower than loadLimitSeconds shows loading failed load and stops the checker', async () => {
	const { run, checkers } = makeRun([], { loadMs: (numbers.signCheck.loadLimitSeconds + 5) * 1000 });
	run.begin(['sign-a']);
	run.allow();
	expect(run.screen).toEqual({ kind: 'loading' });
	await vi.advanceTimersByTimeAsync(numbers.signCheck.loadLimitSeconds * 1000);
	expect(run.screen).toEqual({ kind: 'loading', failed: 'load' });
	expect(run.cameraOn).toBe(false);
	expect(checkers[0].stops).toBe(1);
});

/** A checker whose files are still being downloaded, ready after loadMs. */
const firstDownload = (loadMs: number) => {
	const c = Object.assign(createStandInChecker([], { loadMs }), { downloading: () => true });
	return { c, ...makeRun([], { factory: () => c }) };
};

it('FR-45 camerarun: a first download slower than loadLimitSeconds keeps waiting, and gets ready', async () => {
	const { run, c } = firstDownload((numbers.signCheck.firstLoadLimitSeconds - 5) * 1000);
	run.begin(['sign-a']);
	run.allow();
	await vi.advanceTimersByTimeAsync((numbers.signCheck.firstLoadLimitSeconds - 6) * 1000);
	expect(run.screen).toEqual({ kind: 'loading' });
	await vi.advanceTimersByTimeAsync(1000);
	expect(run.screen).toMatchObject({ kind: 'ready' });
	// The limit ended with the load: it never fails a checker that is ready.
	await vi.advanceTimersByTimeAsync(60_000);
	expect(run.screen).toMatchObject({ kind: 'ready' });
	expect(c.stops).toBe(0);
});

it('FR-45 camerarun: a first download slower than firstLoadLimitSeconds shows loading failed load and stops the checker', async () => {
	const { run, c } = firstDownload((numbers.signCheck.firstLoadLimitSeconds + 5) * 1000);
	run.begin(['sign-a']);
	run.allow();
	await vi.advanceTimersByTimeAsync(numbers.signCheck.firstLoadLimitSeconds * 1000 - 1);
	expect(run.screen).toEqual({ kind: 'loading' });
	await vi.advanceTimersByTimeAsync(1);
	expect(run.screen).toEqual({ kind: 'loading', failed: 'load' });
	expect(run.cameraOn).toBe(false);
	expect(c.stops).toBe(1);
});

/** A checker that waits for the answer to the browser's camera question, then never gets ready. */
const askingChecker = () => {
	let asking = false;
	let tell = () => {};
	const c = Object.assign(createStandInChecker([], { loadMs: 1e9 }), {
		asking: () => asking,
		onCamera: (cb: () => void) => {
			tell = cb;
			return () => (tell = () => {});
		}
	});
	const ask = (open: boolean) => {
		asking = open;
		tell();
	};
	return { c, ask, ...makeRun([], { factory: () => c }) };
};

it('FR-45 camerarun: the load limit starts only when the camera question is answered', async () => {
	const { run, c, ask } = askingChecker();
	const limit = numbers.signCheck.loadLimitSeconds * 1000;
	run.begin(['sign-a']);
	run.allow();
	ask(true);
	await vi.advanceTimersByTimeAsync(limit * 30);
	expect(run.screen).toEqual({ kind: 'loading' });
	ask(false);
	await vi.advanceTimersByTimeAsync(limit - 1);
	expect(run.screen).toEqual({ kind: 'loading' });
	await vi.advanceTimersByTimeAsync(1);
	expect(run.screen).toEqual({ kind: 'loading', failed: 'load' });
	expect(c.stops).toBe(1);
});

it('FR-45 camerarun: Skip for now works while the camera question is open, and nothing fails after it', async () => {
	const { run, c, ask, outcomes } = askingChecker();
	run.begin(['sign-a']);
	run.allow();
	ask(true);
	await vi.advanceTimersByTimeAsync(numbers.signCheck.loadLimitSeconds * 2000);
	run.skip();
	ask(false);
	await vi.advanceTimersByTimeAsync(numbers.signCheck.loadLimitSeconds * 2000);
	expect(outcomes).toEqual([{ t: 'skipped' }, { t: 'item-over' }]);
	expect(run.screen).toBeNull();
	expect(c.stops).toBe(1);
});

it('FR-45 camerarun: downloading is told to the screens while the checker downloads, and ends with it', () => {
	const { run } = firstDownload(1000);
	expect(run.downloading).toBe(false);
	run.begin(['sign-a']);
	run.allow();
	expect(run.downloading).toBe(true);
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const view = () => cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	expect(view()).toMatchObject({ screen: 'checker-loading', state: { downloading: true } });
	run.skip();
	expect(run.downloading).toBe(false);
});

it('FR-45 camerarun: Skip for now works in the longer wait of a first download, and nothing fails after it', async () => {
	const { run, c, outcomes } = firstDownload(1e9);
	run.begin(['sign-a']);
	run.allow();
	await vi.advanceTimersByTimeAsync((numbers.signCheck.loadLimitSeconds + 20) * 1000);
	run.skip();
	await vi.advanceTimersByTimeAsync(numbers.signCheck.firstLoadLimitSeconds * 1000);
	expect(outcomes).toEqual([{ t: 'skipped' }, { t: 'item-over' }]);
	expect(run.screen).toBeNull();
	expect(c.stops).toBe(1);
});

it('camerarun: a matched try reports passed with tryNo 1 and shows passed', async () => {
	let resolveTry!: (a: TryAnswer) => void;
	const custom: SignChecker = {
		state: 'ready',
		stream: null,
		onState: () => () => {},
		start: () => Promise.resolve(),
		tryOnce: () => new Promise<TryAnswer>((r) => (resolveTry = r)),
		stop: vi.fn(),
		openLive: () => NO_LIVE
	};
	const { run, outcomes } = makeRun([], { factory: () => custom });
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1 });
	resolveTry({ kind: 'matched' });
	await flush();
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
});

it('FR-52 camerarun: a not-matched try reports missed and shows missed with the hint', async () => {
	const { run, outcomes } = makeRun([{ kind: 'not-matched', hint: 'light' }]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(outcomes).toEqual([{ t: 'missed', sign: 'sign-a', tryNo: 1 }]);
	expect(run.screen).toEqual({ kind: 'missed', at: 0, tryNo: 2, hint: 'light' });
});

it('camerarun: a cant-see answer uses no try, shows its reason and asks again', async () => {
	const seenScreens: CameraRun['screen'][] = [];
	const { run, outcomes, checkers } = makeRun([
		{ kind: 'cant-see', reason: 'too-dark' as CantSeeReason },
		{ kind: 'matched' }
	]);
	run.onChange(() => seenScreens.push(run.screen));
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(seenScreens).toContainEqual({ kind: 'signing', at: 0, tryNo: 1, cantSee: 'too-dark' });
	expect(checkers[0].asked).toEqual(['sign-a', 'sign-a']);
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
});

it('camerarun: in a lesson the third miss shows the demo replay with the camera off', async () => {
	const { run, outcomes, checkers } = makeRun([
		{ kind: 'not-matched', hint: 'light' },
		{ kind: 'not-matched', hint: 'distance' },
		{ kind: 'not-matched', hint: 'slower' }
	]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, tryNo: 2, hint: 'light' });
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, tryNo: 3, hint: 'distance' });
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, replay: true });
	expect(run.cameraOn).toBe(false);
	expect(checkers[0].stops).toBe(1);
	expect(outcomes).toEqual([
		{ t: 'missed', sign: 'sign-a', tryNo: 1 },
		{ t: 'missed', sign: 'sign-a', tryNo: 2 },
		{ t: 'missed', sign: 'sign-a', tryNo: 3 }
	]);
});

it('camerarun: after the replay three more tries come and the sixth miss leaves only Skip', async () => {
	const misses = Array.from({ length: 3 }, () => ({ kind: 'not-matched' as const, hint: 'slower' as const }));
	const { run, outcomes, checkers } = makeRun(misses);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	run.tryAgain();
	await flush();
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, replay: true });
	// After replay, tryAgain restarts the checker and counts tries from 1 again.
	run.tryAgain();
	await flush();
	expect(checkers.length).toBe(2);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
	run.startTry();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, tryNo: 2, hint: 'slower' });
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, tryNo: 3, hint: 'slower' });
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, hint: 'slower', only: 'skip' });
	expect(outcomes.length).toBe(6);
	expect(outcomes[5]).toEqual({ t: 'missed', sign: 'sign-a', tryNo: 6 });
	// tryAgain does nothing on only:'skip'.
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, hint: 'slower', only: 'skip' });
});

it('camerarun: in a final quest the third miss reports not-passed and shows not-passed', async () => {
	const { run, outcomes, checkers } = makeRun(
		[
			{ kind: 'not-matched', hint: 'light' },
			{ kind: 'not-matched', hint: 'light' },
			{ kind: 'not-matched', hint: 'light' }
		],
		{ activity: 'final' }
	);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	run.tryAgain();
	await flush();
	run.tryAgain();
	await flush();
	expect(run.screen).toEqual({ kind: 'not-passed', at: 0 });
	expect(run.cameraOn).toBe(false);
	expect(checkers[0].stops).toBe(1);
	expect(outcomes).toEqual([
		{ t: 'missed', sign: 'sign-a', tryNo: 1 },
		{ t: 'missed', sign: 'sign-a', tryNo: 2 },
		{ t: 'not-passed', sign: 'sign-a' }
	]);
	run.next();
	await flush();
	expect(run.screen).toBeNull();
	expect(outcomes.at(-1)).toEqual({ t: 'item-over' });
});

it('camerarun: a three-sign item moves on after each pass and each sign keeps its own tries', async () => {
	const { run, outcomes, checkers } = makeRun([
		{ kind: 'not-matched', hint: 'distance' },
		{ kind: 'matched' },
		{ kind: 'matched' },
		{ kind: 'not-matched', hint: 'light' },
		{ kind: 'not-matched', hint: 'slower' },
		{ kind: 'matched' }
	]);
	run.begin(['sign-a', 'sign-b', 'sign-c']);
	run.allow();
	await flush();
	// Sign A: 1 miss, then pass on try 2.
	run.startTry();
	await flush();
	expect(run.screen).toEqual({ kind: 'missed', at: 0, tryNo: 2, hint: 'distance' });
	run.tryAgain();
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	// Next moves to Sign B with camera still on and tries reset to 1.
	run.next();
	expect(run.screen).toEqual({ kind: 'ready', at: 1, tryNo: 1, handsSeen: false });
	expect(run.cameraOn).toBe(true);
	expect(checkers[0].stops).toBe(0);
	run.startTry();
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 1 });
	// Next moves to Sign C: 2 misses, then pass on try 3.
	run.next();
	expect(run.screen).toEqual({ kind: 'ready', at: 2, tryNo: 1, handsSeen: false });
	run.startTry();
	await flush();
	run.tryAgain();
	await flush();
	run.tryAgain();
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 2 });
	// After last sign, next stops checker, clears screen, and reports item-over.
	run.next();
	await flush();
	expect(run.screen).toBeNull();
	expect(run.cameraOn).toBe(false);
	expect(checkers[0].stops).toBe(1);
	expect(outcomes).toEqual([
		{ t: 'missed', sign: 'sign-a', tryNo: 1 },
		{ t: 'passed', sign: 'sign-a', tryNo: 2 },
		{ t: 'passed', sign: 'sign-b', tryNo: 1 },
		{ t: 'missed', sign: 'sign-c', tryNo: 1 },
		{ t: 'missed', sign: 'sign-c', tryNo: 2 },
		{ t: 'passed', sign: 'sign-c', tryNo: 3 },
		{ t: 'item-over' }
	]);
});

it('camerarun: Skip for now on any screen reports skipped then item-over, stops the camera and clears the screen', async () => {
	const cases = ['permission', 'loading', 'problem', 'ready', 'signing', 'passed', 'missed'] as const;
	for (const kind of cases) {
		const outcomes: CameraOutcome[] = [];
		let checkerStops = 0;
		const factory = (): SignChecker => {
			if (kind === 'signing') {
				return {
					state: 'ready',
					stream: null,
					onState: () => () => {},
					start: () => Promise.resolve(),
					tryOnce: () => new Promise<TryAnswer>(() => {}),
					stop: () => (checkerStops += 1),
					openLive: () => NO_LIVE
				};
			}
			const c = createStandInChecker(
				kind === 'missed' ? [{ kind: 'not-matched', hint: 'light' }] : [{ kind: 'matched' }],
				{
					failStart: kind === 'problem' ? 'refused' : undefined,
					loadMs: kind === 'loading' ? 5000 : undefined
				}
			);
			const origStop = c.stop.bind(c);
			c.stop = () => {
				checkerStops += 1;
				origStop();
			};
			return c;
		};
		const run = createCameraRun({
			checker: factory,
			numbers,
			clock,
			activity: 'lesson',
			onOutcome: (o) => {
				outcomes.push(o);
				return Promise.resolve();
			}
		});
		run.begin(['sign-a']);
		if (kind !== 'permission') run.allow();
		if (kind !== 'permission' && kind !== 'loading') await flush();
		if (kind === 'signing' || kind === 'passed' || kind === 'missed') {
			run.startTry();
			if (kind !== 'signing') await flush();
			if (kind === 'passed') await vi.advanceTimersByTimeAsync(NICE_MS);
		}
		expect(run.screen?.kind).toBe(kind);
		const stopsBefore = checkerStops;
		run.skip();
		await flush();
		expect(run.screen).toBeNull();
		expect(run.cameraOn).toBe(false);
		expect(outcomes.slice(-2)).toEqual([{ t: 'skipped' }, { t: 'item-over' }]);
		if (kind === 'loading' || kind === 'ready' || kind === 'signing' || kind === 'passed' || kind === 'missed') {
			expect(checkerStops).toBe(stopsBefore + 1);
		}
	}
});

it('camerarun: stop stops the checker once, clears the screen and a second stop does nothing', async () => {
	let resolveTry!: (a: TryAnswer) => void;
	const stopSpy = vi.fn();
	const custom: SignChecker = {
		state: 'ready',
		stream: null,
		onState: () => () => {},
		start: () => Promise.resolve(),
		tryOnce: () => new Promise<TryAnswer>((r) => (resolveTry = r)),
		stop: stopSpy,
		openLive: () => NO_LIVE
	};
	const { run, outcomes } = makeRun([], { factory: () => custom });
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	const changes = vi.fn();
	run.onChange(changes);
	run.stop();
	expect(stopSpy).toHaveBeenCalledTimes(1);
	expect(run.screen).toBeNull();
	expect(run.cameraOn).toBe(false);
	expect(changes).toHaveBeenCalledTimes(1);
	// A second stop does nothing, and allow() on a stopped run does not restart the checker.
	run.stop();
	run.allow();
	expect(stopSpy).toHaveBeenCalledTimes(1);
	expect(changes).toHaveBeenCalledTimes(1);
	expect(run.screen).toBeNull();
	// An answer that arrives after stop is dropped.
	resolveTry({ kind: 'matched' });
	await flush();
	expect(outcomes).toEqual([]);
	expect(run.screen).toBeNull();
});

it('camerarun: the page going hidden parks the run: camera off and the permission screen', async () => {
	const { run, checkers } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	expect(run.cameraOn).toBe(true);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
	docTarget.visibilityState = 'hidden';
	docTarget.dispatchEvent(new Event('visibilitychange'));
	expect(checkers[0].stops).toBe(1);
	expect(run.cameraOn).toBe(false);
	expect(run.screen).toEqual({ kind: 'permission' });
	// allow restarts the camera afterward.
	docTarget.visibilityState = 'visible';
	run.allow();
	await flush();
	expect(checkers.length).toBe(2);
	expect(run.cameraOn).toBe(true);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
	// Parking on passed (last sign) stops camera without forcing a redo of the already-passed sign.
	run.startTry();
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	docTarget.visibilityState = 'hidden';
	docTarget.dispatchEvent(new Event('visibilitychange'));
	expect(checkers[1].stops).toBe(1);
	expect(run.cameraOn).toBe(false);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	run.stop();
});

it('camerarun: pagehide parks the run the same way', async () => {
	const { run, checkers } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	expect(run.cameraOn).toBe(true);
	winTarget.dispatchEvent(new Event('pagehide'));
	expect(checkers[0].stops).toBe(1);
	expect(run.cameraOn).toBe(false);
	expect(run.screen).toEqual({ kind: 'permission' });
});

it('camerarun: a visible page change leaves the camera on', async () => {
	const { run, checkers } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	expect(run.cameraOn).toBe(true);
	docTarget.visibilityState = 'visible';
	docTarget.dispatchEvent(new Event('visibilitychange'));
	expect(checkers[0].stops).toBe(0);
	expect(run.cameraOn).toBe(true);
	expect(run.screen).toEqual({ kind: 'ready', at: 0, tryNo: 1, handsSeen: false });
});

it('camerarun: afterOutcome maps each outcome to its engine event', () => {
	// Lesson: missed, passed, item-over.
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const stepIdx = state.index;
	const s1 = afterOutcome(plan, state, { t: 'missed', sign: 'sign-a', tryNo: 1 }, NOW);
	expect(s1.tries).toBe(1);
	expect(s1.answers).toEqual([]);
	// item-over before the step is answered leaves state unchanged.
	expect(afterOutcome(plan, s1, { t: 'item-over' }, NOW)).toBe(s1);
	const s2 = afterOutcome(plan, s1, { t: 'passed', sign: 'sign-a', tryNo: 2 }, NOW);
	expect(s2.tries).toBe(0);
	expect(s2.answers).toEqual([{ step: stepIdx, right: true, sign: 'sign-a' }]);
	const s3 = afterOutcome(plan, s2, { t: 'item-over' }, NOW);
	expect(s3.phase).toBe('done');
	expect(afterOutcome(plan, s3, { t: 'item-over' }, NOW)).toBe(s3);
	// Security check: saved run answers hold only step, right, sign (no frames, streams, hand points, or brightness).
	for (const a of s3.answers) {
		expect(Object.keys(a).every((k) => ['step', 'right', 'sign', 'skipped', 'notPassed'].includes(k))).toBe(true);
	}
	// Skipped: moves on immediately, then item-over leaves it unchanged.
	const skipped = afterOutcome(plan, state, { t: 'skipped' }, NOW);
	expect(skipped.phase).toBe('done');
	expect(skipped.answers).toEqual([{ step: stepIdx, right: false, skipped: true }]);
	expect(afterOutcome(plan, skipped, { t: 'item-over' }, NOW)).toBe(skipped);
	// Final quest: not-passed moves on immediately, then item-over leaves it unchanged.
	const fq = makePlan('final', ['sign-a']);
	const fqIdx = fq.state.index;
	const np = afterOutcome(fq.plan, fq.state, { t: 'not-passed', sign: 'sign-a' }, NOW);
	expect(np.phase).toBe('done');
	expect(np.answers).toEqual([{ step: fqIdx, right: false, notPassed: true }]);
	expect(afterOutcome(fq.plan, np, { t: 'item-over' }, NOW)).toBe(np);
});

it('camerarun: afterOutcome gives a pass only to its own sign, once (FR-34)', () => {
	const { plan, state } = makePlan('challenge', ['sign-a', 'sign-b']);
	const pass = (s: RunState, sign: string) => afterOutcome(plan, s, { t: 'passed', sign, tryNo: 1 }, NOW);
	const a = pass(state, 'sign-a');
	expect(pass(a, 'sign-a')).toBe(a); // asked again: not sign-b's pass
	expect(pass(a, 'sign-c')).toBe(a); // not a sign of this item
	expect(pass(a, 'sign-b').answers.map((x) => x.sign)).toEqual(['sign-a', 'sign-b']);
});

it('camerarun: outcomeNote gives first-try-pass on try 1, right after more tries and missed for a miss', () => {
	expect(outcomeNote({ t: 'passed', sign: 'sign-a', tryNo: 1 })).toBe('first-try-pass');
	expect(outcomeNote({ t: 'passed', sign: 'sign-a', tryNo: 2 })).toBe('right');
	expect(outcomeNote({ t: 'missed', sign: 'sign-a', tryNo: 1 })).toBe('missed');
	expect(outcomeNote({ t: 'not-passed', sign: 'sign-a' })).toBeUndefined();
	expect(outcomeNote({ t: 'skipped' })).toBeUndefined();
	expect(outcomeNote({ t: 'item-over' })).toBeUndefined();
});

it('camerarun: every camera view has onSkip', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const onClose = vi.fn();
	const viewFor = (run: CameraRun) => cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose });

	// permission, loading, ready, signing, passed
	let resolveTry!: (a: TryAnswer) => void;
	const { run } = makeRun([], {
		factory: () => ({
			state: 'ready',
			stream: null,
			onState: () => () => {},
			start: () => new Promise<void>((r) => setTimeout(r, 100)),
			tryOnce: () => new Promise<TryAnswer>((r) => (resolveTry = r)),
			stop: () => {},
			openLive: () => NO_LIVE
		})
	});
	run.begin(['sign-a']);
	const vPerm = viewFor(run)!;
	expect(isCameraView(vPerm)).toBe(true);
	expect(vPerm.screen).toBe('camera-permission');
	expect('onSkip' in vPerm.events).toBe(true);

	run.allow();
	const vLoad = viewFor(run)!;
	expect(vLoad.screen).toBe('checker-loading');
	expect('onSkip' in vLoad.events).toBe(true);

	await vi.advanceTimersByTimeAsync(100);
	const vReady = viewFor(run)!;
	expect(vReady.screen).toBe('sign-check-ready');
	expect('onSkip' in vReady.events).toBe(true);

	run.startTry();
	const vSign = viewFor(run)!;
	expect(vSign.screen).toBe('signing');
	expect('onSkip' in vSign.events).toBe(true);

	resolveTry({ kind: 'matched' });
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	const vPass = viewFor(run)!;
	expect(vPass.screen).toBe('sign-passed');
	expect('onSkip' in vPass.events).toBe(true);
	run.stop();

	// missed
	const m = makeRun([{ kind: 'not-matched', hint: 'light' }]);
	m.run.begin(['sign-a']);
	m.run.allow();
	await flush();
	m.run.startTry();
	await flush();
	const vMiss = viewFor(m.run)!;
	expect(vMiss.screen).toBe('sign-missed');
	expect('onSkip' in vMiss.events).toBe(true);
	m.run.stop();

	// problem
	const p = makeRun([], { failStart: 'refused' });
	p.run.begin(['sign-a']);
	p.run.allow();
	await flush();
	const vProb = viewFor(p.run)!;
	expect(vProb.screen).toBe('camera-problem');
	expect('onSkip' in vProb.events).toBe(true);
	p.run.stop();
});

it('camerarun: the signing view says camera on only while the camera is on', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const trackTarget: EventTarget & { readyState: 'live' | 'ended' } = Object.assign(new EventTarget(), { readyState: 'live' as const });
	const fakeStream = { getTracks: () => [trackTarget] } as unknown as MediaStream;
	const custom: SignChecker = {
		state: 'ready',
		stream: fakeStream,
		...cameraOf(trackTarget),
		onState: () => () => {},
		start: () => Promise.resolve(),
		tryOnce: () => new Promise<TryAnswer>(() => {}),
		stop: () => {
			trackTarget.readyState = 'ended';
		},
		openLive: () => NO_LIVE
	};
	const { run } = makeRun([], { factory: () => custom });
	const changes = vi.fn();
	run.onChange(changes);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	const vOn = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	expect(vOn?.screen === 'signing' && vOn.state.camera).toBe('on');
	// Track ends externally: cameraOn becomes false and onChange fires.
	const countBefore = changes.mock.calls.length;
	trackTarget.readyState = 'ended';
	trackTarget.dispatchEvent(new Event('ended'));
	expect(changes.mock.calls.length).toBeGreaterThan(countBefore);
	expect(run.cameraOn).toBe(false);
	const vOff = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	expect(vOff?.screen === 'signing' && vOff.state.camera).toBe('off');
	run.stop();
});

it('FR-54 camerarun: the passed view says camera on until the camera stops, by itself, on a page hide or on Skip', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const passed = async (onOutcome?: (o: CameraOutcome) => Promise<void>) => {
		const track: EventTarget & { readyState: 'live' | 'ended' } = Object.assign(new EventTarget(), { readyState: 'live' as const });
		const checker: SignChecker = {
			state: 'ready',
			stream: { getTracks: () => [track] } as unknown as MediaStream,
			...cameraOf(track),
			onState: () => () => {},
			start: () => Promise.resolve(),
			tryOnce: () => Promise.resolve<TryAnswer>({ kind: 'matched' }),
			stop: () => {
				track.readyState = 'ended';
			},
			openLive: () => NO_LIVE
		};
		const { run } = makeRun([], { factory: () => checker, onOutcome });
		// As the holders draw it: again on every change, and only then.
		let drawn: string | undefined;
		run.onChange(() => {
			const v = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
			drawn = v?.screen === 'sign-passed' ? v.state.camera : undefined;
		});
		run.begin(['sign-a']);
		run.allow();
		await flush();
		run.startTry();
		await flush();
		await vi.advanceTimersByTimeAsync(NICE_MS);
		return { run, track, drawn: () => drawn };
	};

	const ended = await passed();
	expect(ended.drawn()).toBe('on');
	ended.track.readyState = 'ended';
	ended.track.dispatchEvent(new Event('ended'));
	expect(ended.drawn()).toBe('off');
	ended.run.stop();

	const hidden = await passed();
	expect(hidden.drawn()).toBe('on');
	winTarget.dispatchEvent(new Event('pagehide'));
	expect(hidden.drawn()).toBe('off');
	hidden.run.stop();

	// The skip is still being saved, so the passed screen still shows.
	const skipped = await passed((o) => (o.t === 'skipped' ? new Promise(() => {}) : Promise.resolve()));
	expect(skipped.drawn()).toBe('on');
	skipped.run.skip();
	expect(skipped.run.cameraOn).toBe(false);
	expect(skipped.drawn()).toBe('off');
	skipped.run.stop();
});

it('camerarun: cameraView sets photoSrc from sign.media.photo on sign-check-ready and sign-missed', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const { run } = makeRun([
		{ kind: 'not-matched', hint: 'light' },
		{ kind: 'not-matched', hint: 'distance' },
		{ kind: 'not-matched', hint: 'slower' }
	]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	const vReady = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	expect(vReady?.screen).toBe('sign-check-ready');
	if (vReady?.screen === 'sign-check-ready') {
		expect(vReady.state.photoSrc).toBe('media/alphabet/a.webp');
	}
	run.startTry();
	await flush();
	const vMissed = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	expect(vMissed?.screen).toBe('sign-missed');
	if (vMissed?.screen === 'sign-missed') {
		expect(vMissed.state.photoSrc).toBe('media/alphabet/a.webp');
	}
	// After 3rd miss (replay mode), photoSrc is also set.
	run.tryAgain();
	await flush();
	run.tryAgain();
	await flush();
	const vReplay = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	expect(vReplay?.screen).toBe('sign-missed');
	if (vReplay?.screen === 'sign-missed') {
		expect(vReplay.state.replay).toBe(true);
		expect(vReplay.state.photoSrc).toBe('media/alphabet/a.webp');
	}
	run.stop();
});

it("camerarun: live-picture FR-50 the ready, signing and missed views carry the checker's live stream, and none once it stops", async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const track: EventTarget & { readyState: 'live' | 'ended' } = Object.assign(new EventTarget(), { readyState: 'live' as const });
	const fakeStream = { getTracks: () => [track] } as unknown as MediaStream;
	let answer!: (a: TryAnswer) => void;
	const { run } = makeRun([], {
		factory: () => ({
			state: 'ready',
			stream: fakeStream,
			...cameraOf(track),
			onState: () => () => {},
			start: () => Promise.resolve(),
			tryOnce: () => new Promise<TryAnswer>((r) => (answer = r)),
			stop: () => {},
			openLive: () => NO_LIVE
		})
	});
	const view = () => cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
	run.begin(['sign-a']);
	expect(run.stream).toBeNull();
	run.allow();
	await flush();
	const vReady = view();
	expect(vReady?.screen === 'sign-check-ready' && vReady.state.stream).toBe(fakeStream);
	run.startTry();
	const vSign = view();
	expect(vSign?.screen === 'signing' && vSign.state.stream).toBe(fakeStream);
	answer({ kind: 'not-matched', hint: 'light' });
	await flush();
	const vMiss = view();
	expect(vMiss?.screen === 'sign-missed' && !vMiss.state.replay && vMiss.state.stream).toBe(fakeStream);
	// The camera ends while the Missed screen waits: no frozen picture stays, and the stopped screen comes.
	track.readyState = 'ended';
	track.dispatchEvent(new Event('ended'));
	expect(run.stream).toBeNull();
	expect(view()).toMatchObject({ screen: 'checker-loading', state: { failed: 'stopped' } });
	run.stop();
	expect(run.stream).toBeNull();
});

/** A checker whose live feed is a spy: the test sends the cues itself. */
function spyLive() {
	const cueCbs = new Set<(c: LiveCue) => void>();
	const close = vi.fn();
	const feed: LiveFeed = { onFrame: () => () => {}, onCue: (cb) => (cueCbs.add(cb), () => void cueCbs.delete(cb)), close };
	let answer!: (a: TryAnswer) => void;
	const opened = vi.fn(() => feed);
	const checker: SignChecker = {
		state: 'ready',
		stream: null,
		onState: () => () => {},
		start: () => Promise.resolve(),
		tryOnce: () => new Promise<TryAnswer>((r) => (answer = r)),
		stop: () => {},
		openLive: opened
	};
	return { feed, close, opened, checker, cue: (c: LiveCue) => [...cueCbs].forEach((cb) => cb(c)), answer: (a: TryAnswer) => answer(a), cueCbs };
}

it('camerarun: live F-487 the run opens the feed after start and closes it on stop, park and skip', async () => {
	const s = spyLive();
	const { run } = makeRun([], { factory: () => s.checker });
	run.begin(['sign-a']);
	run.allow();
	expect(s.opened).not.toHaveBeenCalled();
	expect(run.live).toBeNull();
	await flush();
	expect(s.opened).toHaveBeenCalledTimes(1);
	expect(run.live).toBe(s.feed);
	expect(s.cueCbs.size).toBe(1);
	run.stop();
	expect(s.close).toHaveBeenCalledTimes(1);
	expect(s.cueCbs.size).toBe(0);
	expect(run.live).toBeNull();

	// The page going hidden parks the run: the feed closes with the camera.
	run.begin(['sign-a']);
	await flush();
	expect(s.opened).toHaveBeenCalledTimes(2);
	docTarget.visibilityState = 'hidden';
	docTarget.dispatchEvent(new Event('visibilitychange'));
	expect(s.close).toHaveBeenCalledTimes(2);
	expect(run.live).toBeNull();

	docTarget.visibilityState = 'visible';
	run.allow();
	await flush();
	run.skip();
	expect(s.close).toHaveBeenCalledTimes(3);
	expect(run.live).toBeNull();
	await flush();
});

it('camerarun: live F-454 each cue (sent only on a change by the feed) reaches the view and enters no screen state', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const s = spyLive();
	const { run } = makeRun([], { factory: () => s.checker });
	const view = () => cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} })!;
	run.begin(['sign-a']);
	expect(view().live).toBeNull();
	expect(view().cue).toEqual({ say: null, seen: false, corner: 'right' });
	run.allow();
	await flush();
	run.startTry();
	const changes = vi.fn();
	run.onChange(changes);
	const before = run.screen;
	s.cue({ say: 'hold', seen: true, corner: 'left' });
	expect(changes).toHaveBeenCalledTimes(1);
	expect(run.screen).toEqual(before);
	const v = view();
	expect(v.screen).toBe('signing');
	expect(v.live).toBe(s.feed);
	expect(v.cue).toEqual({ say: 'hold', seen: true, corner: 'left' });
	run.stop();
	expect(run.cue).toEqual({ say: null, seen: false, corner: 'right' });
	// A cue after the feed closed changes nothing.
	s.cue({ say: 'no-hand', seen: false, corner: 'right' });
	expect(run.cue).toEqual({ say: null, seen: false, corner: 'right' });
});

it("camerarun: live F-471 after a can't-see answer the next try keeps the can't-see look until the hand is seen", async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const { run, outcomes } = makeRun([
		{ kind: 'cant-see', reason: 'no-hand', live: [{ show: 'gone', ms: 800 }] },
		{ kind: 'matched', live: [{ show: 'gone', ms: 400 }, { show: 'away', ms: 1000 }, { show: 'match', ms: 1200 }] }
	]);
	const view = () => cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} })!;
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await vi.advanceTimersByTimeAsync(900);
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1, cantSee: 'no-hand' });
	expect(run.cue.seen).toBe(false);
	// The second try's gone stretch: still the can't-see look.
	await vi.advanceTimersByTimeAsync(300);
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1, cantSee: 'no-hand' });
	// The hand is back and seen: after the cue's steadiness the strip asks for the sign again, still try 1.
	await vi.advanceTimersByTimeAsync(600);
	expect(run.cue.seen).toBe(true);
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1 });
	const v = view();
	expect(v.screen === 'signing' && v.state.cantSee).toBeUndefined();
	await vi.advanceTimersByTimeAsync(2000);
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	run.stop();
});

it("camerarun: when light is back after a too-dark answer the strip stops saying it is dark, still the same try", async () => {
	const s = spyLive();
	const { run } = makeRun([], { factory: () => s.checker });
	run.begin(['sign-a']);
	run.allow();
	await flush();
	s.cue({ say: 'too-dark', seen: false, corner: 'right' });
	run.startTry();
	s.answer({ kind: 'cant-see', reason: 'too-dark' });
	await vi.advanceTimersByTimeAsync(1);
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1, cantSee: 'too-dark' });
	s.cue({ say: null, seen: false, corner: 'right' });
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1 });
	// Another reason waits for the hand, as before.
	s.answer({ kind: 'cant-see', reason: 'no-hand' });
	await vi.advanceTimersByTimeAsync(1);
	s.cue({ say: 'no-hand', seen: false, corner: 'right' });
	s.cue({ say: null, seen: false, corner: 'left' });
	expect(run.screen).toEqual({ kind: 'signing', at: 0, tryNo: 1, cantSee: 'no-hand' });
	run.stop();
});

it('camerarun: live F-491 the screen, the outcomes and the run state carry nothing live', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const { run, outcomes } = makeRun([
		{ kind: 'not-matched', hint: 'slower', live: [{ show: 'away', ms: 600 }, { show: 'gone', ms: 800 }] },
		{ kind: 'matched', live: [{ show: 'match', ms: 1200 }] }
	]);
	const screens: unknown[] = [];
	let changes = 0;
	run.onChange(() => (changes += 1, screens.push(run.screen)));
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await vi.advanceTimersByTimeAsync(1500);
	run.tryAgain();
	await vi.advanceTimersByTimeAsync(1500);
	expect(outcomes.map((o) => o.t)).toEqual(['missed', 'passed']);
	// About 70 frames went by; the run changed only on its own steps and a few cue changes.
	expect(changes).toBeLessThan(15);
	let s: RunState = state;
	for (const o of outcomes) s = afterOutcome(plan, s, o, NOW);
	const LIVE_KEYS = /"(hand|hands|points|ring|matching|cue|say|seen|corner|live|aspect|mark)"/;
	for (const x of [...screens, ...outcomes, s]) expect(JSON.stringify(x)).not.toMatch(LIVE_KEYS);
	run.stop();
});

it('camerarun: nice F-473 a saved pass holds the Nice look for NICE_MS, camera on, then shows passed', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a']);
	const { run, outcomes, checkers } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	expect(run.screen).toEqual({ kind: 'nice', at: 0, tryNo: 1 });
	expect(run.cameraOn).toBe(true);
	// The same signing screen, so the frame never remounts; it holds the Nice look, with Skip and close (FR-45).
	const v = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} })!;
	expect(v.screen).toBe('signing');
	expect(v.screen === 'signing' && v.state.nice).toBe(true);
	expect(v.screen === 'signing' && v.state.cantSee).toBeUndefined();
	await vi.advanceTimersByTimeAsync(NICE_MS - 1);
	expect(run.screen?.kind).toBe('nice');
	await vi.advanceTimersByTimeAsync(1);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	expect(checkers[0].stops).toBe(0);
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	run.stop();
});

it('camerarun: nice F-473 FR-45 Skip and close during the Nice moment move on to passed and record no skip', async () => {
	const { plan, state } = makePlan('lesson', ['sign-a', 'sign-b']);
	for (const how of ['skip', 'close'] as const) {
		const { run, outcomes, checkers } = makeRun([{ kind: 'matched' }]);
		run.begin(['sign-a', 'sign-b']);
		run.allow();
		await flush();
		run.startTry();
		await flush();
		expect(run.screen?.kind).toBe('nice');
		const v = cameraView({ run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} })!;
		if (v.screen !== 'signing') throw new Error('the Nice moment is the signing screen');
		if (how === 'skip') v.events.onSkip();
		else v.events.onClose();
		await flush();
		expect(run.screen).toEqual({ kind: 'passed', at: 0 });
		expect(checkers[0].stops).toBe(0);
		// The pass stands: no skip, no item-over, and the timer that would open passed again is gone.
		expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
		expect(vi.getTimerCount()).toBe(0);
		await vi.advanceTimersByTimeAsync(NICE_MS);
		expect(run.screen).toEqual({ kind: 'passed', at: 0 });
		// The next Skip is a real one, on the passed screen.
		run.skip();
		await flush();
		expect(outcomes.slice(1)).toEqual([{ t: 'skipped' }, { t: 'item-over' }]);
	}
});

it('camerarun: nice F-473 a Skip tap while the pass is saving records no skip and lands on passed', async () => {
	let save!: () => void;
	const outcomes: CameraOutcome[] = [];
	const { run } = makeRun([{ kind: 'matched' }], {
		onOutcome: (o) => {
			outcomes.push(o);
			return o.t === 'passed' ? new Promise<void>((r) => (save = r)) : Promise.resolve();
		}
	});
	run.begin(['sign-a', 'sign-b']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	run.skip();
	save();
	await flush();
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	run.stop();
});

it('camerarun: nice F-473 stop and page hide clear the Nice timer', async () => {
	const a = makeRun([{ kind: 'matched' }]);
	a.run.begin(['sign-a']);
	a.run.allow();
	await flush();
	a.run.startTry();
	await flush();
	expect(a.run.screen?.kind).toBe('nice');
	a.run.stop();
	expect(vi.getTimerCount()).toBe(0);
	expect(a.run.screen).toBeNull();

	// Hidden during the moment: the pass is saved, so it parks like the passed screen (next sign, camera off).
	const b = makeRun([{ kind: 'matched' }]);
	b.run.begin(['sign-a', 'sign-b']);
	b.run.allow();
	await flush();
	b.run.startTry();
	await flush();
	expect(b.run.screen?.kind).toBe('nice');
	docTarget.visibilityState = 'hidden';
	docTarget.dispatchEvent(new Event('visibilitychange'));
	expect(vi.getTimerCount()).toBe(0);
	expect(b.run.cameraOn).toBe(false);
	expect(b.run.screen).toEqual({ kind: 'permission' });
	expect(b.outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	b.run.stop();
});

it('camerarun: nice F-473 hidden during the Nice moment on the last sign lands on passed, camera off', async () => {
	const { run, outcomes } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(run.screen?.kind).toBe('nice');
	winTarget.dispatchEvent(new Event('pagehide'));
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	expect(run.cameraOn).toBe(false);
	expect(vi.getTimerCount()).toBe(0);
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	run.stop();
});

it('camerarun: nice F-473 FR-45 Skip during a save that never ends shows passed at once and records no skip', async () => {
	const outcomes: CameraOutcome[] = [];
	const { run } = makeRun([{ kind: 'matched' }], {
		onOutcome: (o) => {
			outcomes.push(o);
			return o.t === 'passed' ? new Promise<void>(() => {}) : Promise.resolve();
		}
	});
	run.begin(['sign-a', 'sign-b']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(run.screen?.kind).toBe('signing');
	run.skip();
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	await vi.advanceTimersByTimeAsync(NICE_MS);
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	// Next still works from there.
	run.next();
	expect(run.screen).toEqual({ kind: 'ready', at: 1, tryNo: 1, handsSeen: false });
	run.stop();
});

it('camerarun: nice F-473 a stopped run that finishes its old save never lets a Skip during the new save through', async () => {
	const saves: (() => void)[] = [];
	const outcomes: CameraOutcome[] = [];
	const { run } = makeRun([{ kind: 'matched' }, { kind: 'matched' }], {
		onOutcome: (o) => {
			outcomes.push(o);
			return o.t === 'passed' ? new Promise<void>((r) => saves.push(r)) : Promise.resolve();
		}
	});
	run.begin(['sign-a', 'sign-b']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	// The first save hangs; the run begins again and reaches a second save.
	run.begin(['sign-a', 'sign-b']);
	await flush();
	run.startTry();
	await flush();
	expect(saves.length).toBe(2);
	saves[0]();
	await flush();
	run.skip();
	await flush();
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	expect(outcomes.filter((o) => o.t === 'skipped')).toEqual([]);
	run.stop();
});

it('camerarun: nice F-473 a double Skip tap through the Nice moment records no skip; a later Skip does', async () => {
	const { run, outcomes } = makeRun([{ kind: 'matched' }]);
	run.begin(['sign-a', 'sign-b']);
	run.allow();
	await flush();
	run.startTry();
	await flush();
	expect(run.screen?.kind).toBe('nice');
	run.skip();
	await vi.advanceTimersByTimeAsync(SKIP_TWICE_MS - 1);
	run.skip();
	await flush();
	expect(run.screen).toEqual({ kind: 'passed', at: 0 });
	expect(outcomes).toEqual([{ t: 'passed', sign: 'sign-a', tryNo: 1 }]);
	await vi.advanceTimersByTimeAsync(1);
	run.skip();
	await flush();
	expect(outcomes.slice(1)).toEqual([{ t: 'skipped' }, { t: 'item-over' }]);
});

/** The website's own checker and camera on a made-up device, with the answers of [script]; no real camera, no picture. */
function deviceRun(script: TryAnswer[] = [], opts: { permission?: 'prompt' | 'granted'; activity?: Activity; onOutcome?: (o: CameraOutcome) => Promise<void> } = {}) {
	const track: EventTarget & { readyState: string; stop: () => void } = Object.assign(new EventTarget(), { readyState: 'live', stop: () => void (track.readyState = 'ended') });
	const permission = Object.assign(new EventTarget(), { state: opts.permission ?? 'prompt' });
	let answer!: (s: MediaStream) => void;
	let loaded!: () => void;
	const getUserMedia = vi.fn(() => new Promise<MediaStream>((done) => (answer = done)));
	vi.stubGlobal('window', winTarget);
	vi.stubGlobal('navigator', { mediaDevices: { getUserMedia }, permissions: { query: () => Promise.resolve(permission) } });
	const factory = (): SignChecker => {
		const real = createWebChecker({
			loadModels: () => new Promise((done) => (loaded = () => done({ hand: new Uint8Array(), checker: { version: 1, signs: {} }, wasmDir: '' }))),
			createEyes: () => ({ start: () => Promise.resolve(), onFrame: () => () => {}, stop: () => {} })
		});
		return Object.assign(Object.create(real) as SignChecker, { tryOnce: () => Promise.resolve(script.shift()!) });
	};
	const { run } = makeRun([], { factory, activity: opts.activity, onOutcome: opts.onOutcome });
	const { plan, state } = makePlan('lesson', ['sign-a', 'sign-b']);
	// As the holders draw it: the header's mark from the run, again on every change, and only then.
	let drawn: ReturnType<typeof cameraView>;
	run.onChange(() => (drawn = cameraView({ run, c: content, plan, state, header: { ...header, cameraOff: !run.cameraOn }, l: 'en', n: numbers, onClose: () => {} })));
	return {
		run,
		/** What the learner sees now: the screen, and whether its marks say the camera is on. */
		shows: () => `${drawn?.screen} ${drawn?.state.header.cameraOff ? 'off' : 'on'}`,
		drawn: () => drawn,
		async allowed() {
			permission.state = 'granted';
			permission.dispatchEvent(new Event('change'));
			await flush();
		},
		async opened() {
			track.readyState = 'live';
			answer({ getTracks: () => [track], getVideoTracks: () => [track] } as unknown as MediaStream);
			await flush();
		},
		async loaded() {
			loaded();
			await flush();
		},
		async ready(signs: SignId[] = ['sign-a']) {
			run.begin(signs);
			run.allow();
			await flush();
			await this.opened();
			await this.loaded();
		},
		async unplug() {
			track.readyState = 'ended';
			track.dispatchEvent(new Event('ended'));
			await flush();
		}
	};
}

it('FR-54 camerarun: while it loads the marks say off until the camera may open, then on', async () => {
	const asked = deviceRun();
	asked.run.begin(['sign-a']);
	asked.run.allow();
	await flush();
	expect(asked.shows()).toBe('checker-loading off'); // the browser's question is not answered yet
	await asked.allowed();
	expect(asked.shows()).toBe('checker-loading on');
	await asked.opened();
	expect(asked.shows()).toBe('checker-loading on');
	await asked.loaded();
	expect(asked.shows()).toBe('sign-check-ready on');
	asked.run.stop();

	const before = deviceRun([], { permission: 'granted' }); // allowed on an earlier visit: no question comes
	before.run.begin(['sign-a']);
	before.run.allow();
	await flush();
	expect(before.shows()).toBe('checker-loading on');
	await before.opened();
	await before.unplug(); // lost while the models load
	expect(before.shows()).toBe('checker-loading off');
	before.run.stop();
});

it('FR-54 camerarun: a camera lost on the ready or missed screen shows the stopped screen, as one lost in a try does', async () => {
	const ready = deviceRun();
	await ready.ready();
	expect(ready.shows()).toBe('sign-check-ready on');
	await ready.unplug();
	expect(ready.run.screen).toEqual({ kind: 'loading', failed: 'stopped' });
	expect(ready.shows()).toBe('checker-loading off');
	ready.run.stop();

	const missed = deviceRun([{ kind: 'not-matched', hint: 'light' }]);
	await missed.ready();
	missed.run.startTry();
	await flush();
	expect(missed.shows()).toBe('sign-missed on');
	await missed.unplug();
	expect(missed.run.screen).toEqual({ kind: 'loading', failed: 'stopped' });
	expect(missed.shows()).toBe('checker-loading off');
	missed.run.stop();
});

it('FR-54 camerarun: a camera lost on the passed screen keeps the pass with the mark off, and Next shows the stopped screen', async () => {
	const r = deviceRun([{ kind: 'matched' }]);
	await r.ready(['sign-a', 'sign-b']);
	r.run.startTry();
	await flush();
	await vi.advanceTimersByTimeAsync(NICE_MS);
	const mark = () => {
		const v = r.drawn();
		return v?.screen === 'sign-passed' ? v.state.camera : undefined;
	};
	expect(mark()).toBe('on');
	await r.unplug();
	expect(r.shows()).toBe('sign-passed off');
	expect(mark()).toBe('off');
	r.run.next();
	expect(r.run.screen).toEqual({ kind: 'loading', failed: 'stopped' });
	r.run.stop();
});

it('FR-44 FR-54 camerarun: a camera lost when no try is left keeps the missed screen with the mark off', async () => {
	const miss: TryAnswer = { kind: 'not-matched', hint: 'light' };
	const r = deviceRun([miss, miss, miss, miss, miss, miss]);
	await r.ready();
	for (let i = 0; i < 3; i++) {
		r.run.startTry();
		await flush();
	}
	r.run.tryAgain(); // after the demo replay: the camera again
	await flush();
	await r.opened();
	await r.loaded();
	for (let i = 0; i < 3; i++) {
		r.run.startTry();
		await flush();
	}
	expect(r.run.screen).toMatchObject({ kind: 'missed', only: 'skip' });
	expect(r.shows()).toBe('sign-missed on');
	await r.unplug();
	expect(r.run.screen).toMatchObject({ kind: 'missed', only: 'skip' });
	expect(r.shows()).toBe('sign-missed off');
	r.run.stop();
});

it('FR-54 camerarun: Skip turns the marks off at once on every camera screen, before the skip is saved', async () => {
	const slow = (o: CameraOutcome) => (o.t === 'skipped' ? new Promise<void>(() => {}) : Promise.resolve());
	const ready = deviceRun([], { onOutcome: slow });
	await ready.ready();
	ready.run.skip();
	expect(ready.shows()).toBe('sign-check-ready off');
	ready.run.stop();

	const missed = deviceRun([{ kind: 'not-matched', hint: 'light' }], { onOutcome: slow });
	await missed.ready();
	missed.run.startTry();
	await flush();
	missed.run.skip();
	expect(missed.shows()).toBe('sign-missed off');
	missed.run.stop();

	const signing = makeRun([], {
		onOutcome: slow,
		factory: () => ({ ...createStandInChecker([]), state: 'ready', tryOnce: () => new Promise<TryAnswer>(() => {}) })
	});
	const { plan, state } = makePlan('lesson', ['sign-a']);
	let drawn: string | undefined;
	signing.run.onChange(() => {
		const v = cameraView({ run: signing.run, c: content, plan, state, header, l: 'en', n: numbers, onClose: () => {} });
		drawn = v?.screen === 'signing' ? v.state.camera : undefined;
	});
	signing.run.begin(['sign-a']);
	signing.run.allow();
	await flush();
	signing.run.startTry();
	expect(drawn).toBe('on');
	signing.run.skip();
	expect(drawn).toBe('off');
	signing.run.stop();
});
