import { globSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { describe, expect, it, vi } from 'vitest';
import * as signcheckIndex from './index.ts';
import {
	CheckerError,
	createUnavailableChecker,
	type CheckerFailure,
	type CheckerState,
	type LiveCue,
	type LiveFeed,
	type LiveFrame,
	type TryAnswer
} from './signchecker.ts';
import {
	createStandInChecker,
	STANDIN_HOLD_MS,
	STANDIN_KEY,
	STANDIN_MARK,
	standInFromStorage,
	type StandInStep
} from './standin.ts';

describe('signcheck plug and stand-in', () => {
	it('unavailable: start() rejects with failure load, tryOnce() rejects and never gives matched, stop() is safe to call twice', async () => {
		const checker = createUnavailableChecker();
		expect(checker.state).toBe('loading');
		expect(checker.stream).toBeNull();

		const states: CheckerState[] = [];
		const off = checker.onState((s) => states.push(s));

		await expect(checker.start()).rejects.toSatisfy(
			(err: unknown) => err instanceof CheckerError && err.failure === 'load'
		);
		await expect(checker.tryOnce('sign-a', 3000)).rejects.toSatisfy(
			(err: unknown) => err instanceof CheckerError && err.failure === 'load'
		);

		expect(() => {
			checker.stop();
			checker.stop();
		}).not.toThrow();
		off();
		expect(checker.state).toBe('loading');
		expect(states).toEqual([]);
	});

	it('standin: FR-41 an answer never names another sign', async () => {
		// @ts-expect-error FR-41: not-matched never names another sign
		const badNotMatched: TryAnswer = { kind: 'not-matched', hint: 'light', sign: 'sign-b' };
		// @ts-expect-error FR-41: cant-see never names another sign
		const badCantSee: TryAnswer = { kind: 'cant-see', reason: 'too-dark', other: 'sign-b' };
		// @ts-expect-error FR-41: matched never names another sign
		const badMatched: TryAnswer = { kind: 'matched', sign: 'sign-b' };
		expect([badNotMatched, badCantSee, badMatched]).toHaveLength(3);

		const script: StandInStep[] = [
			{ kind: 'matched' },
			{ kind: 'not-matched', hint: 'light' },
			{ kind: 'not-matched', hint: 'distance' },
			{ kind: 'not-matched', hint: 'slower' },
			{ kind: 'cant-see', reason: 'no-hand' },
			{ kind: 'cant-see', reason: 'partly-out' },
			{ kind: 'cant-see', reason: 'too-dark' },
			{ kind: 'cant-see', reason: 'too-far' }
		];
		const allowedKeys = new Set(['kind', 'hint', 'reason']);
		const checker = createStandInChecker(script);
		await checker.start();

		for (const expected of script) {
			const answer = await checker.tryOnce('sign-a', 3000);
			expect(answer).toEqual(expected);
			for (const key of Object.keys(answer)) {
				expect(allowedKeys.has(key)).toBe(true);
			}
		}
	});

	it('standin: scripted answers come back in order, then the script is used up', async () => {
		const checker = createStandInChecker([
			{ kind: 'not-matched', hint: 'slower' },
			{ kind: 'matched' }
		]);
		await checker.start();

		await expect(checker.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'not-matched', hint: 'slower' });
		await expect(checker.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'matched' });
		await expect(checker.tryOnce('sign-a', 3000)).rejects.toSatisfy(
			(err: unknown) => err instanceof Error && err.message.startsWith(STANDIN_MARK)
		);
	});

	it('standin: start() moves loading to ready and counts starts; stop() counts stops and goes back to loading', async () => {
		const checker = createStandInChecker([]);
		const seen: CheckerState[] = [];
		const off = checker.onState((s) => seen.push(s));

		expect(checker.state).toBe('loading');
		expect(checker.stream).toBeNull();
		expect(checker.starts).toBe(0);
		expect(checker.stops).toBe(0);

		await checker.start();
		expect(checker.state).toBe('ready');
		expect(checker.starts).toBe(1);
		expect(seen).toEqual(['ready']);

		checker.stop();
		expect(checker.state).toBe('loading');
		expect(checker.stops).toBe(1);
		expect(seen).toEqual(['ready', 'loading']);

		off();
		await checker.start();
		checker.stop();
		expect(checker.starts).toBe(2);
		expect(checker.stops).toBe(2);
		expect(seen).toEqual(['ready', 'loading']);
	});

	it('standin: handsSeen(true) moves ready to hands-seen and handsSeen(false) moves it back; while loading it does nothing', async () => {
		const checker = createStandInChecker([]);
		const seen: CheckerState[] = [];
		checker.onState((s) => seen.push(s));

		checker.handsSeen(true);
		checker.handsSeen(false);
		expect(checker.state).toBe('loading');
		expect(seen).toEqual([]);

		await checker.start();
		checker.handsSeen(true);
		expect(checker.state).toBe('hands-seen');

		checker.handsSeen(false);
		expect(checker.state).toBe('ready');
		expect(seen).toEqual(['ready', 'hands-seen', 'ready']);
	});

	const failures: CheckerFailure[] = ['load', 'too-old', 'stopped', 'refused', 'blocked', 'missing', 'in-use'];
	it.each(failures)(
		'standin: failStart rejects start() with a CheckerError of that failure and the state stays loading (%s)',
		async (failure) => {
			const checker = createStandInChecker([], { failStart: failure });
			await expect(checker.start()).rejects.toSatisfy(
				(err: unknown) => err instanceof CheckerError && err.failure === failure
			);
			expect(checker.state).toBe('loading');
		}
	);

	it('standin: asked lists the signs tryOnce was asked, in order', async () => {
		const checker = createStandInChecker([
			{ kind: 'matched' },
			{ kind: 'cant-see', reason: 'no-hand' },
			{ kind: 'matched' }
		]);
		await checker.start();

		await checker.tryOnce('sign-a', 3000);
		await checker.tryOnce('sign-b', 3000);
		await checker.tryOnce('sign-c', 3000);
		expect(checker.asked).toEqual(['sign-a', 'sign-b', 'sign-c']);
	});

	it('standin: loadMs keeps the state loading until that time', async () => {
		vi.useFakeTimers();
		try {
			const checker = createStandInChecker([], { loadMs: 250 });
			const pending = checker.start();
			expect(checker.state).toBe('loading');

			await vi.advanceTimersByTimeAsync(249);
			expect(checker.state).toBe('loading');

			await vi.advanceTimersByTimeAsync(1);
			await pending;
			expect(checker.state).toBe('ready');

			checker.stop();
			const first = checker.start();
			const second = checker.start();
			await expect(first).rejects.toSatisfy(
				(err: unknown) => err instanceof CheckerError && err.failure === 'stopped'
			);
			checker.stop();
			await expect(second).rejects.toSatisfy(
				(err: unknown) => err instanceof CheckerError && err.failure === 'stopped'
			);
			await vi.advanceTimersByTimeAsync(500);
			expect(checker.state).toBe('loading');
		} finally {
			vi.useRealTimers();
		}
	});

	it('standin: nothing in the app imports the stand-in except wiring.ts and tests', () => {
		expect(Object.keys(signcheckIndex)).not.toContain('createStandInChecker');
		expect(Object.keys(signcheckIndex)).not.toContain('STANDIN_MARK');

		const srcDir = fileURLToPath(new URL('../../', import.meta.url));
		const files = globSync('**/*.{ts,svelte,js,mjs}', { cwd: srcDir });
		const offenders: string[] = [];

		for (const file of files) {
			const norm = file.replaceAll('\\', '/');
			if (norm === 'routes/wiring.ts' || norm.endsWith('.test.ts') || norm === 'lib/signcheck/standin.ts') continue;
			const lower = readFileSync(join(srcDir, file), 'utf8').toLowerCase();
			if (lower.includes('signcheck/standin') || (norm.startsWith('lib/signcheck/') && lower.includes('./standin'))) {
				offenders.push(`web/src/${norm}`);
			}
		}

		expect(offenders).toEqual([]);
	});

	it('standin: standInFromStorage plays the script it finds', async () => {
		const stored = JSON.stringify({
			script: [
				{ kind: 'not-matched', hint: 'distance' },
				{ kind: 'cant-see', reason: 'too-dark' },
				{ kind: 'matched' }
			],
			loadMs: 0
		});
		const storage = { getItem: (key: string) => (key === STANDIN_KEY ? stored : null) };

		const first = standInFromStorage(storage);
		await first.start();
		await expect(first.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'not-matched', hint: 'distance' });
		await expect(first.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'cant-see', reason: 'too-dark' });
		await expect(first.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'matched' });

		// Each call starts the script again from its first answer.
		const second = standInFromStorage(storage);
		await second.start();
		await expect(second.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'not-matched', hint: 'distance' });

		const failing = standInFromStorage({
			getItem: (key: string) => (key === STANDIN_KEY ? JSON.stringify({ script: [], failStart: 'refused' }) : null)
		});
		await expect(failing.start()).rejects.toSatisfy(
			(err: unknown) => err instanceof CheckerError && err.failure === 'refused'
		);
	});

	it('standin: standInFromStorage throws FSLQ-STANDIN when the key is missing', () => {
		const empty = { getItem: () => null };
		expect(() => standInFromStorage(empty)).toThrow(STANDIN_MARK);
	});

	it('standin: standInFromStorage refuses an unknown reason, hint or failStart', () => {
		const from = (raw: string) => standInFromStorage({ getItem: (key) => (key === STANDIN_KEY ? raw : null) });
		const badPayloads = [
			'not-json',
			JSON.stringify(null),
			JSON.stringify({ script: 'not-an-array' }),
			JSON.stringify({ script: [{ kind: 'bogus' }] }),
			JSON.stringify({ script: [{ kind: 'not-matched', hint: 'unknown-hint' }] }),
			JSON.stringify({ script: [{ kind: 'cant-see', reason: 'unknown-reason' }] }),
			JSON.stringify({ script: [{ kind: 'matched', sign: 'sign-b' }] }),
			JSON.stringify({ script: [], fail: 'refused' }),
			JSON.stringify({ script: [], failStart: 'unknown-failure' }),
			JSON.stringify({ script: [], loadMs: -1 }),
			JSON.stringify({ script: [], loadMs: 2_147_483_648 }),
			JSON.stringify({ script: [], loadMs: 'fast' })
		];
		for (const payload of badPayloads) {
			expect(() => from(payload)).toThrow(STANDIN_MARK);
		}
	});
});

describe('standin live feed (LH-3, F-460)', () => {
	type Seen = { shots: LiveFrame[]; cues: LiveCue[] };
	const watch = (feed: LiveFeed): Seen => {
		const seen: Seen = { shots: [], cues: [] };
		feed.onFrame((f) => seen.shots.push(f));
		feed.onCue((c) => seen.cues.push(c));
		return seen;
	};

	it('plays not matching, then matching with the ring rising to full, then gives the scripted answer', async () => {
		vi.useFakeTimers();
		try {
			const checker = createStandInChecker([
				{ kind: 'matched', live: [{ show: 'away', ms: 400 }, { show: 'match', ms: STANDIN_HOLD_MS + 200 }] }
			]);
			await checker.start();
			const seen = watch(checker.openLive());
			let answer: TryAnswer | null = null;
			void checker.tryOnce('sign-a', 3000).then((a) => (answer = a));
			await vi.advanceTimersByTimeAsync(300);
			expect(answer).toBeNull();
			expect(seen.shots.length).toBeGreaterThan(0);
			expect(seen.shots.every((f) => !f.matching && f.ring === 0 && f.hand?.length === 21)).toBe(true);
			await vi.advanceTimersByTimeAsync(2000);
			expect(answer).toEqual({ kind: 'matched' });
			const matching = seen.shots.filter((f) => f.matching);
			expect(matching.length).toBeGreaterThan(0);
			const rings = matching.map((f) => f.ring);
			expect(rings).toEqual([...rings].sort((a, b) => a - b));
			expect(rings.at(-1)).toBe(1);
			expect(seen.cues.some((c) => c.say === 'hold' && c.seen)).toBe(true);
		} finally {
			vi.useRealTimers();
		}
	});

	it('a can\'t-see stretch shows no hand and says no-hand', async () => {
		vi.useFakeTimers();
		try {
			const checker = createStandInChecker([{ kind: 'cant-see', reason: 'no-hand', live: [{ show: 'gone', ms: 1000 }] }]);
			await checker.start();
			const seen = watch(checker.openLive());
			const done = checker.tryOnce('sign-a', 3000);
			await vi.advanceTimersByTimeAsync(1100);
			await expect(done).resolves.toEqual({ kind: 'cant-see', reason: 'no-hand' });
			expect(seen.shots.every((f) => f.hand === null && !f.matching && f.ring === 0)).toBe(true);
			expect(seen.cues.at(-1)?.say).toBe('no-hand');
		} finally {
			vi.useRealTimers();
		}
	});

	it('each try starts the ring over', async () => {
		vi.useFakeTimers();
		try {
			const half: StandInStep = { kind: 'not-matched', hint: 'slower', live: [{ show: 'match', ms: STANDIN_HOLD_MS / 2 }] };
			const checker = createStandInChecker([half, half]);
			await checker.start();
			const seen = watch(checker.openLive());
			const first = checker.tryOnce('sign-a', 3000);
			await vi.advanceTimersByTimeAsync(STANDIN_HOLD_MS);
			await first;
			const firstCount = seen.shots.length;
			expect(seen.shots.at(-2)?.ring).toBeGreaterThan(0.3);
			// After the answer one frame with no try in flight lets go of the ring.
			expect(seen.shots.at(-1)).toMatchObject({ matching: false, ring: 0 });
			const second = checker.tryOnce('sign-a', 3000);
			await vi.advanceTimersByTimeAsync(STANDIN_HOLD_MS);
			await second;
			expect(seen.shots[firstCount].ring).toBe(0);
			expect(seen.shots.at(-2)?.ring).toBeLessThan(1);
		} finally {
			vi.useRealTimers();
		}
	});

	it('the answer comes at the same time with or without an open feed', async () => {
		vi.useFakeTimers();
		try {
			const timeTo = async (open: boolean) => {
				const checker = createStandInChecker([{ kind: 'matched', live: [{ show: 'match', ms: 600 }] }]);
				await checker.start();
				if (open) watch(checker.openLive());
				let done = false;
				void checker.tryOnce('sign-a', 3000).then(() => (done = true));
				let ms = 0;
				while (!done) {
					await vi.advanceTimersByTimeAsync(10);
					ms += 10;
				}
				return ms;
			};
			expect(await timeTo(true)).toBe(await timeTo(false));
		} finally {
			vi.useRealTimers();
		}
	});

	it('without a live script the feed sends nothing and the answer comes at once', async () => {
		const checker = createStandInChecker([{ kind: 'matched' }]);
		await checker.start();
		const seen = watch(checker.openLive());
		await expect(checker.tryOnce('sign-a', 3000)).resolves.toEqual({ kind: 'matched' });
		await new Promise((r) => setTimeout(r, 100));
		expect(seen).toEqual({ shots: [], cues: [] });
	});

	it('with two tries at once only the newest one\'s frames go out', async () => {
		vi.useFakeTimers();
		try {
			const long: StandInStep = { kind: 'matched', live: [{ show: 'match', ms: STANDIN_HOLD_MS + 400 }] };
			const checker = createStandInChecker([long, long]);
			await checker.start();
			const seen = watch(checker.openLive());
			const first = checker.tryOnce('sign-a', 3000);
			await vi.advanceTimersByTimeAsync(200);
			const second = checker.tryOnce('sign-a', 3000);
			await vi.advanceTimersByTimeAsync(3000);
			await Promise.all([first, second]);
			const rings = seen.shots.filter((f) => f.matching).map((f) => f.ring);
			expect(rings.at(-1)).toBe(1);
			const after = rings.slice(rings.indexOf(0, 1));
			expect(after).toEqual([...after].sort((a, b) => a - b));
		} finally {
			vi.useRealTimers();
		}
	});

	it('stop() ends a playing try and closes the feed', async () => {
		vi.useFakeTimers();
		try {
			const checker = createStandInChecker([{ kind: 'matched', live: [{ show: 'match', ms: 2000 }] }]);
			await checker.start();
			const seen = watch(checker.openLive());
			const done = checker.tryOnce('sign-a', 3000);
			const caught = expect(done).rejects.toSatisfy((e: unknown) => e instanceof CheckerError && e.failure === 'stopped');
			await vi.advanceTimersByTimeAsync(200);
			checker.stop();
			await caught;
			const count = seen.shots.length;
			await vi.advanceTimersByTimeAsync(3000);
			expect(seen.shots.length).toBe(count);
		} finally {
			vi.useRealTimers();
		}
	});

	it('standInFromStorage reads a live script and refuses a bad one', () => {
		const from = (script: unknown[]) =>
			standInFromStorage({ getItem: (key) => (key === STANDIN_KEY ? JSON.stringify({ script }) : null) });
		expect(() => from([{ kind: 'matched', live: [{ show: 'away', ms: 100 }, { show: 'match', ms: 100 }, { show: 'gone', ms: 100 }] }])).not.toThrow();
		for (const live of [
			'match',
			[{ show: 'wave', ms: 100 }],
			[{ show: 'match', ms: 0 }],
			[{ show: 'match', ms: 60_001 }],
			[{ show: 'match', ms: 'long' }],
			[{ show: 'match', ms: 100, sign: 'sign-b' }]
		]) {
			expect(() => from([{ kind: 'matched', live }])).toThrow(STANDIN_MARK);
		}
	});
});
