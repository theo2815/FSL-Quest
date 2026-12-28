import { describe, expect, it, vi } from 'vitest';
import { numbers } from '#lib/data/rules.ts';
import { beginTrail, CheckerError, NO_LIVE, note, type CheckerFailure, type LiveFrame, type SignChecker, type TryAnswer } from '#lib/signcheck/index.ts';
import { EMPTY, rowOf, TEST_PAGE } from './counts.ts';
import { createSignCheckTestHolder } from './signchecktest.holder.svelte.ts';

// The holder of the Sign Check test page (sign-check-test-page) over a hand-driven checker: each try waits for `answer`.
const SIGNS = ['sign-a', 'sign-b', 'sign-u'];
const until = (check: () => void) => vi.waitFor(check);

function setup(opts: { fail?: CheckerFailure; slow?: boolean; downloading?: boolean; stored?: Record<string, string>; noCopy?: boolean } = {}) {
	const made: { asked: string[]; stops: number; answers: ((a: TryAnswer) => void)[]; frame(f: LiveFrame): void; lost(): void; open(): void }[] = [];
	const kept: Record<string, string> = { ...opts.stored };
	const copied: string[] = [];
	let clock = 0;
	const checker = (): SignChecker => {
		let on = false;
		const cams = new Set<() => void>();
		const frames = new Set<(f: LiveFrame) => void>();
		const setOn = (next: boolean) => {
			on = next;
			for (const cb of [...cams]) cb();
		};
		let open = () => {};
		const me = {
			asked: [] as string[],
			stops: 0,
			answers: [] as ((a: TryAnswer) => void)[],
			frame: (f: LiveFrame) => frames.forEach((cb) => cb(f)),
			lost: () => setOn(false),
			open: () => open()
		};
		made.push(me);
		return {
			state: 'ready',
			stream: null,
			onState: () => () => {},
			async start() {
				beginTrail();
				note('camera asked');
				if (opts.fail) throw new CheckerError(opts.fail);
				setOn(true);
				if (opts.slow) await new Promise<void>((done) => (open = done));
			},
			tryOnce(sign) {
				me.asked.push(sign);
				return new Promise((done) => me.answers.push(done));
			},
			stop() {
				me.stops++;
				setOn(false);
			},
			downloading: () => opts.downloading ?? false,
			cameraOn: () => on,
			onCamera(cb) {
				cams.add(cb);
				return () => void cams.delete(cb);
			},
			openLive: () => ({ ...NO_LIVE, onFrame: (cb) => (frames.add(cb), () => void frames.delete(cb)) })
		};
	};
	const h = createSignCheckTestHolder({
		checker,
		numbers,
		signs: SIGNS,
		letters: [...SIGNS, 'sign-r'],
		sign: (id) => ({ name: `Letter ${id.at(-1)}` }),
		file: 'version 3 (0123456789ab)',
		browser: 'A phone browser',
		storage: { getItem: (k) => kept[k] ?? null, setItem: (k, v) => void (kept[k] = v) },
		now: () => (clock += 40),
		copy: (text) => (opts.noCopy ? Promise.reject(new Error('no')) : (copied.push(text), Promise.resolve())),
		back: vi.fn()
	});
	return { h, made, kept, copied };
}

describe('sign-check-test holder', () => {
	it('sign-check-test: one tap on a letter opens the camera and starts its try; the answer is counted', async () => {
		const { h, made, kept } = setup();
		expect(h.view).toMatchObject({ phase: 'idle', asked: 'sign-a', cameraOn: false });
		h.events.onPick('sign-b');
		await until(() => expect(h.view.phase).toBe('trying'));
		expect(h.view).toMatchObject({ asked: 'sign-b', cameraOn: true });
		expect(made[0].asked).toEqual(['sign-b']);
		made[0].answers[0]({ kind: 'matched' });
		await until(() => expect(h.view.phase).toBe('result'));
		expect(h.view).toMatchObject({ why: null, outcome: 'matched' });
		expect(rowOf(h.view.counts, 'sign-b', 'sign-b')).toMatchObject({ matched: 1, tries: 1 });
		expect(kept[TEST_PAGE]).toContain('sign-b');
	});

	it('FR-54 sign-check-test: the camera stays on between letters: Try again and Next letter use the same one', async () => {
		const { h, made } = setup();
		h.events.onPick('sign-u');
		await until(() => expect(made[0].answers).toHaveLength(1));
		made[0].answers[0]({ kind: 'not-matched', hint: 'slower' });
		await until(() => expect(h.view.phase).toBe('result'));
		h.events.onAgain();
		await until(() => expect(made[0].answers).toHaveLength(2));
		made[0].answers[1]({ kind: 'cant-see', reason: 'too-far' });
		await until(() => expect(h.view.why).toBe('too-far'));
		// After the last letter comes the first one.
		h.events.onNext();
		await until(() => expect(made[0].asked).toEqual(['sign-u', 'sign-u', 'sign-a']));
		expect(made).toHaveLength(1);
		expect(made[0].stops).toBe(0);
		expect(rowOf(h.view.counts, 'sign-u', 'sign-u')).toMatchObject({ matched: 0, tries: 2, misses: { slower: 1, 'too-far': 1 } });
	});

	it('sign-check-test: another letter in the middle of a try drops that try: its late answer is not counted or shown', async () => {
		const { h, made } = setup();
		h.events.onPick('sign-a');
		await until(() => expect(made[0].answers).toHaveLength(1));
		h.events.onPick('sign-b');
		await until(() => expect(made[0].answers).toHaveLength(2));
		made[0].answers[0]({ kind: 'matched' });
		await Promise.resolve();
		expect(h.view).toMatchObject({ phase: 'trying', asked: 'sign-b' });
		made[0].answers[1]({ kind: 'not-matched', hint: 'light' });
		await until(() => expect(h.view.phase).toBe('result'));
		expect(h.view.counts.rows.map((r) => r.asked)).toEqual(['sign-b']);
	});

	it('sign-check-test: the drawn hand is green and the ring fills only for the try on screen', async () => {
		const { h, made } = setup();
		const match: LiveFrame = { hand: null, aspect: 4 / 3, matching: true, ring: 0.5 };
		h.events.onPick('sign-a');
		await until(() => expect(made[0].answers).toHaveLength(1));
		const seen: LiveFrame[] = [];
		h.view.feed!.onFrame((f) => void seen.push(f));
		made[0].frame(match);
		made[0].answers[0]({ kind: 'matched' });
		await until(() => expect(h.view.phase).toBe('result'));
		made[0].frame(match);
		expect(seen).toEqual([match, { ...match, matching: false, ring: 0 }]);
	});

	it('sign-check-test: a letter tapped while the camera opens is the one that is tried', async () => {
		const { h, made } = setup({ slow: true });
		h.events.onPick('sign-a');
		expect(h.view.phase).toBe('opening');
		h.events.onPick('sign-u');
		made[0].open();
		await until(() => expect(h.view.phase).toBe('trying'));
		expect(made).toHaveLength(1);
		expect(made[0].asked).toEqual(['sign-u']);
	});

	it('sign-check-test: a wrong try is counted under the letter really signed', async () => {
		const { h, made } = setup();
		h.events.onWrong(true);
		h.events.onSigned('sign-r');
		h.events.onPick('sign-u');
		await until(() => expect(made[0].answers).toHaveLength(1));
		// The mark is fixed while its try runs.
		h.events.onWrong(false);
		h.events.onSigned(null);
		expect(h.view).toMatchObject({ wrong: true, signed: 'sign-r' });
		made[0].answers[0]({ kind: 'matched' });
		await until(() => expect(h.view.phase).toBe('result'));
		expect(h.view.counts.rows).toEqual([{ asked: 'sign-u', signed: 'sign-r', matched: 1, tries: 1, misses: {} }]);
		// The message is of the try that ran, also when the choice changes for the next one.
		expect(h.view.outcome).toBe('accepted');
		h.events.onWrong(false);
		expect(h.view.outcome).toBe('accepted');
		h.events.onAgain();
		expect(h.view.outcome).toBeNull();
	});

	it('sign-check-test: a wrong try cannot name the asked letter as the letter signed: the pick is let go', async () => {
		const { h, made } = setup();
		h.events.onWrong(true);
		h.events.onSigned('sign-u');
		h.events.onPick('sign-u');
		await until(() => expect(made[0].answers).toHaveLength(1));
		expect(h.view.signed).toBeNull();
		made[0].answers[0]({ kind: 'not-matched', hint: 'slower' });
		await until(() => expect(h.view.phase).toBe('result'));
		expect(h.view.counts.rows).toMatchObject([{ asked: 'sign-u', signed: null, tries: 1 }]);
	});

	it.each(['turn off', 'leave'])('FR-54 sign-check-test: %s ends the camera at once and the running try is not counted', async (how) => {
		const { h, made } = setup();
		h.events.onPick('sign-a');
		await until(() => expect(made[0].answers).toHaveLength(1));
		if (how === 'leave') h.stop('the page was hidden');
		else h.events.onTurnOff();
		expect(h.view).toMatchObject({ phase: 'idle', cameraOn: false, feed: null, stream: null });
		expect(made[0].stops).toBe(1);
		made[0].answers[0]({ kind: 'matched' });
		await Promise.resolve();
		expect(h.view.counts).toEqual(EMPTY);
		// The next tap opens a new camera.
		h.events.onPick('sign-a');
		await until(() => expect(h.view.phase).toBe('trying'));
		expect(made).toHaveLength(2);
	});

	it('FR-54 sign-check-test: a camera turned off while it still opens starts no try', async () => {
		const { h, made } = setup({ slow: true });
		h.events.onPick('sign-a');
		h.events.onTurnOff();
		made[0].open();
		await Promise.resolve();
		await Promise.resolve();
		expect(h.view).toMatchObject({ phase: 'idle', cameraOn: false });
		expect(made[0].asked).toEqual([]);
	});

	it.each(['refused', 'blocked', 'missing', 'in-use', 'load', 'too-old'] as const)('FR-46 sign-check-test: a camera that fails (%s) is said, counts nothing, and Try again asks for it again', async (fail) => {
		const { h, made } = setup({ fail });
		h.events.onPick('sign-a');
		await until(() => expect(h.view.phase).toBe('problem'));
		expect(h.view).toMatchObject({ failure: fail, cameraOn: false, counts: EMPTY });
		h.events.onAgain();
		await until(() => expect(made).toHaveLength(2));
		await until(() => expect(h.view.phase).toBe('problem'));
	});

	it('sign-check-test: a camera that ends by itself is said as stopped', async () => {
		const { h, made } = setup();
		h.events.onPick('sign-a');
		await until(() => expect(made[0].answers).toHaveLength(1));
		made[0].lost();
		expect(h.view).toMatchObject({ phase: 'problem', failure: 'stopped', cameraOn: false });
	});

	it('sign-check-test: a checker that does not load in time ends the camera and says so', async () => {
		vi.useFakeTimers();
		try {
			const { h, made } = setup({ slow: true });
			h.events.onPick('sign-a');
			await vi.advanceTimersByTimeAsync(numbers.signCheck.loadLimitSeconds * 1000);
			expect(h.view).toMatchObject({ phase: 'problem', failure: 'load', cameraOn: false });
			expect(made[0].stops).toBe(1);
		} finally {
			vi.useRealTimers();
		}
	});

	it('sign-check-test: a first download gets the longer limit', async () => {
		vi.useFakeTimers();
		try {
			const { h } = setup({ slow: true, downloading: true });
			h.events.onPick('sign-a');
			await vi.advanceTimersByTimeAsync(numbers.signCheck.firstLoadLimitSeconds * 1000 - 1);
			expect(h.view).toMatchObject({ phase: 'opening' });
			await vi.advanceTimersByTimeAsync(1);
			expect(h.view).toMatchObject({ phase: 'problem', failure: 'load', cameraOn: false });
		} finally {
			vi.useRealTimers();
		}
	});

	it('sign-check-test: Copy results hands over the text with the measured frames a second, and says when it could not', async () => {
		const { h, made, copied } = setup();
		h.events.onPick('sign-a');
		await until(() => expect(made[0].answers).toHaveLength(1));
		for (let i = 0; i < 26; i++) made[0].frame({ hand: null, aspect: 4 / 3, matching: false, ring: 0 });
		made[0].answers[0]({ kind: 'matched' });
		await until(() => expect(h.view.phase).toBe('result'));
		h.events.onCopy();
		await until(() => expect(h.view.copied).toBe('yes'));
		// A frame every 40 ms.
		expect(copied[0]).toContain('Camera: 25.0 frames a second');
		expect(copied[0]).toContain('A: 1 of 1');
		expect(copied[0]).toContain('No camera check yet: R');

		const shut = setup({ noCopy: true });
		shut.h.events.onCopy();
		await until(() => expect(shut.h.view.copied).toBe('no'));
	});

	it('sign-check-test: Clear counts needs a second tap, and any other tap calls it off', async () => {
		const { h, made, kept } = setup();
		h.events.onPick('sign-a');
		await until(() => expect(made[0].answers).toHaveLength(1));
		made[0].answers[0]({ kind: 'matched' });
		await until(() => expect(h.view.phase).toBe('result'));
		h.events.onClear();
		expect(h.view.clearing).toBe(true);
		h.events.onWrong(true);
		expect(h.view.clearing).toBe(false);
		h.events.onClear();
		expect(h.view.counts.rows).toHaveLength(1);
		h.events.onClear();
		expect(h.view).toMatchObject({ counts: EMPTY, clearing: false });
		expect(kept[TEST_PAGE]).toBe(JSON.stringify(EMPTY));
	});
});

describe('sign-check-test problem report', () => {
	it('NFR-35 sign-check-test: Copy results after a failed opening names the problem, its step and the browser', async () => {
		const { h, copied } = setup({ fail: 'in-use' });
		h.events.onPick('sign-a');
		await until(() => expect(h.view.phase).toBe('problem'));
		h.events.onCopy();
		expect(copied[0]).toMatch(/Last problem: in-use\nSteps of the last opening:\n\d+\.\d s camera asked\nBrowser: A phone browser$/);
	});

	it('NFR-35 sign-check-test: an opening that is still waiting says so, and the time limit is a step', async () => {
		vi.useFakeTimers();
		try {
			const { h, copied } = setup({ slow: true });
			h.events.onPick('sign-a');
			await vi.advanceTimersByTimeAsync(10);
			h.events.onCopy();
			expect(copied[0]).toContain('Last problem: none, still opening');
			await vi.advanceTimersByTimeAsync(numbers.signCheck.loadLimitSeconds * 1000);
			expect(h.view).toMatchObject({ phase: 'problem', failure: 'load' });
			h.events.onCopy();
			expect(copied[1]).toMatch(/Last problem: load\n[^]*s the time limit ended it\nBrowser/);
		} finally {
			vi.useRealTimers();
		}
	});
});
