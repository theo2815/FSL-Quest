import 'fake-indexeddb/auto';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import { AccuracyDb, createAccuracy, type AccuracyStore } from '#lib/data/accuracy.ts';
import { numbers } from '#lib/data/rules.ts';
import type { CheckerFailure, TryAnswer } from '#lib/signcheck/index.ts';
import { createStandInChecker } from '#lib/signcheck/standin.ts';
import { createAccuracyHolder, type AccuracyDeps } from './accuracytest.holder.svelte.ts';
import { tallyLines } from './tally.ts';

// Test mode's holder (S3-20b; FR-129, FR-54): one try at a time over a stand-in checker, counts in a store of its own.
const clock: Clock = () => '2026-12-07T10:00:00.000Z';
const SIGNS = [
	{ id: 'sign-a', label: 'Sign A' },
	{ id: 'sign-b', label: 'Sign B' }
];
let n = 0;

afterEach(() => {
	vi.unstubAllGlobals();
});

/** Deps over a fresh database; every checker the holder makes is kept, in order. */
function deps(script: TryAnswer[] = [{ kind: 'matched' }], opts?: { failStart?: CheckerFailure; loadMs?: number }) {
	const made: ReturnType<typeof createStandInChecker>[] = [];
	const saved: [string, string][] = [];
	const store: AccuracyStore = createAccuracy(new AccuracyDb(`accuracy-holder-${++n}`));
	const back = vi.fn();
	const d: AccuracyDeps = {
		checker: () => {
			// One script shared by every checker: the holder makes a fresh one for each try.
			const c = createStandInChecker(script.slice(made.length), opts);
			made.push(c);
			return c;
		},
		numbers,
		store,
		signs: SIGNS,
		clock,
		save: (name, text) => saved.push([name, text]),
		back
	};
	return { d, made, saved, store, back };
}

async function started(d: AccuracyDeps) {
	const h = createAccuracyHolder(d);
	await h.start();
	return h;
}

async function oneTry(h: Awaited<ReturnType<typeof started>>) {
	h.events.onTry();
	await vi.waitFor(() => expect(['result', 'problem']).toContain(h.view.view));
}

describe('accuracy holder', () => {
	it('accuracy holder: start shows the idle view with the first sign chosen and the saved counts', async () => {
		const { d, store } = deps();
		await store.addTry('sign-b', 'correct', 'matched');
		const h = await started(d);
		expect(h.view.view).toBe('idle');
		expect(h.view.signs).toEqual([
			{ id: 'sign-a', label: 'Sign A', chosen: true },
			{ id: 'sign-b', label: 'Sign B', chosen: false }
		]);
		expect(h.view.intent).toBe('correct');
		expect(h.view.lines).toEqual(tallyLines(await store.readTries()));
		expect(h.view.lines).toHaveLength(1);
	});

	it('accuracy holder: Run one try starts the checker, asks the chosen sign for tryWindowSeconds in milliseconds, adds the try with the chosen mark, and shows the result', async () => {
		const { d, made, store } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		h.events.onPickSign('sign-b');
		const asked: [string, number][] = [];
		const factory = d.checker;
		d.checker = () => {
			const c = factory();
			const real = c.tryOnce.bind(c);
			c.tryOnce = (sign, ms) => (asked.push([sign, ms]), real(sign, ms));
			return c;
		};
		await oneTry(h);
		expect(made[0].starts).toBe(1);
		expect(asked).toEqual([['sign-b', numbers.signCheck.tryWindowSeconds * 1000]]);
		expect(await store.readTries()).toEqual([{ key: 'sign-b|correct', sign: 'sign-b', intent: 'correct', matched: 1, notMatched: 0, cantSee: 0 }]);
		expect(h.view.view).toBe('result');
		expect(h.view.outcome).toBe('matched');
		expect(h.view.lines).toEqual(tallyLines(await store.readTries()));
	});

	it('accuracy holder: the checker is stopped after every try, matched or not', async () => {
		const { d, made } = deps([{ kind: 'matched' }, { kind: 'not-matched', hint: 'light' }]);
		const h = await started(d);
		await oneTry(h);
		expect(made[0].stops).toBe(1);
		await oneTry(h);
		expect(h.view.outcome).toBe('not-matched');
		expect(made.map((c) => c.stops)).toEqual([1, 1]);
	});

	it('accuracy holder: a cant-see answer adds one cantSee and no matched or notMatched', async () => {
		const { d, store } = deps([{ kind: 'cant-see', reason: 'too-dark' }]);
		const h = await started(d);
		await oneTry(h);
		expect(h.view.outcome).toBe('cant-see');
		expect(await store.readTries()).toEqual([{ key: 'sign-a|correct', sign: 'sign-a', intent: 'correct', matched: 0, notMatched: 0, cantSee: 1 }]);
	});

	it('accuracy holder: a start failure shows the problem view, adds nothing and stops the checker', async () => {
		const { d, made, store } = deps([{ kind: 'matched' }], { failStart: 'refused' });
		const h = await started(d);
		await oneTry(h);
		expect(h.view.view).toBe('problem');
		expect(await store.readTries()).toEqual([]);
		expect(made[0].stops).toBe(1);
	});

	it('accuracy holder: changing the mark changes the row of the next try', async () => {
		const { d, store } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		h.events.onIntent('wrong');
		expect(h.view.intent).toBe('wrong');
		await oneTry(h);
		expect(await store.readTries()).toEqual([{ key: 'sign-a|wrong', sign: 'sign-a', intent: 'wrong', matched: 1, notMatched: 0, cantSee: 0 }]);
	});

	it('accuracy holder: Save counts hands one file named accuracy-2026-12-07.json holding exportTries to save', async () => {
		const { d, saved, store } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		await oneTry(h);
		h.events.onSave();
		await vi.waitFor(() => expect(h.view.savedName).toBe('accuracy-2026-12-07.json'));
		expect(saved).toEqual([['accuracy-2026-12-07.json', await store.exportTries()]]);
	});

	it('accuracy holder: Clear counts empties the lines', async () => {
		const { d, store } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		await oneTry(h);
		expect(h.view.lines).toHaveLength(1);
		h.events.onClear();
		await vi.waitFor(() => expect(h.view.lines).toEqual([]));
		expect(await store.readTries()).toEqual([]);
		expect(h.view.outcome).toBeUndefined();
	});

	it('accuracy holder: Clear counts first hands the counts to save, so a mis-tap loses nothing', async () => {
		const { d, saved, store } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		await oneTry(h);
		const before = await store.exportTries();
		h.events.onClear();
		await vi.waitFor(() => expect(h.view.lines).toEqual([]));
		expect(saved).toEqual([['accuracy-2026-12-07.json', before]]);
		expect(h.view.savedName).toBe('accuracy-2026-12-07.json');
	});

	it('accuracy holder: a checker that cannot be made shows the problem view and adds nothing', async () => {
		const { d, store } = deps();
		d.checker = () => {
			throw new Error('no checker');
		};
		const h = await started(d);
		await oneTry(h);
		expect(h.view.view).toBe('problem');
		expect(await store.readTries()).toEqual([]);
	});

	it('accuracy holder: the sign and the mark cannot change during a try', async () => {
		const { d } = deps([{ kind: 'matched' }], { loadMs: 60_000 });
		const h = await started(d);
		h.events.onTry();
		expect(h.view.view).toBe('trying');
		h.events.onPickSign('sign-b');
		h.events.onIntent('wrong');
		expect(h.view.signs[0].chosen).toBe(true);
		expect(h.view.intent).toBe('correct');
		h.stop();
	});

	it('accuracy holder: start after stop lets a try run again (a page back from the cache)', async () => {
		const { d } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		h.stop();
		await h.start();
		await oneTry(h);
		expect(h.view.view).toBe('result');
	});

	it('accuracy holder: a full run calls no fetch, no sendBeacon and no XMLHttpRequest', async () => {
		const fetch = vi.fn();
		const sendBeacon = vi.fn();
		const xhr = vi.fn();
		vi.stubGlobal('fetch', fetch);
		vi.stubGlobal('navigator', { sendBeacon });
		vi.stubGlobal('XMLHttpRequest', xhr);
		const { d, back } = deps([{ kind: 'matched' }, { kind: 'cant-see', reason: 'no-hand' }]);
		const h = await started(d);
		await oneTry(h);
		h.events.onPickSign('sign-b');
		h.events.onIntent('wrong');
		await oneTry(h);
		h.events.onSave();
		await vi.waitFor(() => expect(h.view.savedName).toBeDefined());
		h.events.onClear();
		await vi.waitFor(() => expect(h.view.lines).toEqual([]));
		h.events.onBack();
		expect(back).toHaveBeenCalledOnce();
		expect(fetch).not.toHaveBeenCalled();
		expect(sendBeacon).not.toHaveBeenCalled();
		expect(xhr).not.toHaveBeenCalled();
	});

	// A store that cannot be read or written shows one plain line, and the counts stay as they were (security Note 5).
	const broken = (store: AccuracyStore, name: keyof AccuracyStore): AccuracyStore => ({
		...store,
		[name]: () => Promise.reject(new Error('store down'))
	});

	it('accuracy holder: a store that cannot be read on start shows the failed line and no counts', async () => {
		const { d } = deps();
		d.store = broken(d.store, 'readTries');
		const h = await started(d);
		expect(h.view.view).toBe('idle');
		expect(h.view.failed).toBe(true);
		expect(h.view.lines).toEqual([]);
	});

	it('accuracy holder: a Save the store cannot export shows the failed line, saves nothing and no Saved as', async () => {
		const { d, saved } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		await oneTry(h);
		const lines = h.view.lines;
		d.store = broken(d.store, 'exportTries');
		h.events.onSave();
		await vi.waitFor(() => expect(h.view.failed).toBe(true));
		expect(saved).toEqual([]);
		expect(h.view.savedName).toBeUndefined();
		expect(h.view.lines).toEqual(lines);
	});

	it('accuracy holder: a Clear the store cannot do shows the failed line and keeps the counts', async () => {
		const { d } = deps([{ kind: 'matched' }]);
		const h = await started(d);
		await oneTry(h);
		const lines = h.view.lines;
		d.store = broken(d.store, 'clearTries');
		h.events.onClear();
		await vi.waitFor(() => expect(h.view.failed).toBe(true));
		expect(h.view.lines).toEqual(lines);
		expect(h.view.lines).toHaveLength(1);
		expect(h.view.savedName).toBeUndefined();
	});

	it('accuracy holder: a try the store cannot write shows the failed line, not the camera problem, and the counts unchanged', async () => {
		const { d, made } = deps([{ kind: 'matched' }]);
		d.store = broken(d.store, 'addTry');
		const h = await started(d);
		h.events.onTry();
		await vi.waitFor(() => expect(h.view.failed).toBe(true));
		expect(h.view.view).not.toBe('problem');
		expect(h.view.view).not.toBe('trying');
		expect(h.view.outcome).toBeUndefined();
		expect(h.view.lines).toEqual([]);
		expect(made[0].stops).toBeGreaterThanOrEqual(1);
	});

	it('accuracy holder: stop stops a running checker', async () => {
		const { d, made, store } = deps([{ kind: 'matched' }], { loadMs: 60_000 });
		const h = await started(d);
		h.events.onTry();
		expect(h.view.view).toBe('trying');
		h.stop();
		expect(made[0].stops).toBeGreaterThanOrEqual(1);
		await new Promise((r) => setTimeout(r, 0));
		expect(await store.readTries()).toEqual([]);
	});
});
