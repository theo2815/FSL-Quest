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
	type TryAnswer
} from './signchecker.ts';
import { createStandInChecker, STANDIN_KEY, STANDIN_MARK, standInFromStorage, type StandInStep } from './standin.ts';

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
