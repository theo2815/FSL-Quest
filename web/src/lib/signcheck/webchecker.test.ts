import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import type { SignId } from '#lib/core/ids.ts';
import type { Camera } from './camera.ts';
import type { Eyes } from './eyes.ts';
import type { HandFrame, SignEntry } from './judge.ts';
import type { CheckerFile, ModelBundle } from './load.ts';
import { CheckerError, type CheckerState } from './signchecker.ts';
import { createWebChecker } from './webchecker.ts';

// Synthetic examples only: the real takes of S3-17 are internet-temp and never enter git (plan log 2026-12-09 later).
type Example = { name: string; input: { sign: SignId; checker: SignEntry; others: Record<string, SignEntry>; frames: HandFrame[] } };
const examples = (JSON.parse(readFileSync(new URL('../../../../shared/rules/signcheck/hold-synthetic.json', import.meta.url), 'utf8')) as { examples: Example[] })
	.examples;
const example = (name: string) => examples.find((x) => x.name === name)!.input;
const matched = example('hold-matches-inside-line-for-hold-time');
const lookAlike = example('hold-look-alike-pose-not-matched');
const fileOf = (x: Example['input']): CheckerFile => ({ version: 1, signs: { ...x.others, [x.sign]: x.checker } });

function rig(opts: { file?: CheckerFile; cameraFails?: CheckerError; loadFails?: boolean; frames?: HandFrame[] } = {}) {
	const stream = {} as MediaStream;
	const log: string[] = [];
	const callbacks = new Set<(f: HandFrame) => void>();
	let open: MediaStream | null = null;
	const camera: Camera = {
		async open() {
			log.push('camera.open');
			if (opts.cameraFails) throw opts.cameraFails;
			return (open = stream);
		},
		get stream() {
			return open;
		},
		stop() {
			log.push('camera.stop');
			open = null;
		}
	};
	const emit = (f: HandFrame) => callbacks.forEach((cb) => cb(f));
	const eyes: Eyes = {
		async start(s) {
			log.push(s === stream ? 'eyes.start' : 'eyes.start(wrong stream)');
		},
		onFrame(cb) {
			callbacks.add(cb);
			return () => void callbacks.delete(cb);
		},
		stop() {
			log.push('eyes.stop');
			callbacks.clear();
		}
	};
	const checker = createWebChecker({
		createCamera: () => camera,
		createEyes: () => eyes,
		loadModels: async (): Promise<ModelBundle> => {
			log.push('loadModels');
			if (opts.loadFails) throw new Error('checker');
			return { hand: new Uint8Array(), checker: opts.file ?? fileOf(matched), wasmDir: '/models/wasm/' };
		},
		// The window ends at once, after the frames the test hands in have come.
		wait: async (ms) => {
			log.push(`wait ${ms}`);
			(opts.frames ?? []).forEach(emit);
		}
	});
	return { checker, log, emit, stream };
}

const noHand = (t: number): HandFrame => ({ t, light: 0.5, hands: [] });

describe('webchecker', () => {
	it('webchecker: start opens the camera, loads the models, starts the eyes and ends ready', async () => {
		const { checker, log, stream } = rig();
		const states: CheckerState[] = [];
		checker.onState((s) => states.push(s));
		await checker.start();
		expect(log).toEqual(['camera.open', 'loadModels', 'eyes.start']);
		expect(checker.state).toBe('ready');
		expect(states.at(-1)).toBe('ready');
		expect(checker.stream).toBe(stream);
	});

	it('webchecker: a frame with a hand makes the state hands-seen and a frame without one makes it ready again', async () => {
		const { checker, emit } = rig();
		await checker.start();
		emit(matched.frames[0]);
		expect(checker.state).toBe('hands-seen');
		emit(noHand(1));
		expect(checker.state).toBe('ready');
	});

	it('webchecker: tryOnce collects frames for windowMs and answers matched for a saved window of the right letter', async () => {
		const { checker, log } = rig({ frames: matched.frames });
		await checker.start();
		expect(await checker.tryOnce(matched.sign, 3000)).toEqual({ kind: 'matched' });
		expect(log).toContain('wait 3000');
	});

	it('webchecker: tryOnce answers not-matched for a saved window of another letter', async () => {
		const { checker } = rig({ file: fileOf(lookAlike), frames: lookAlike.frames });
		await checker.start();
		expect(await checker.tryOnce(lookAlike.sign, 3000)).toEqual({ kind: 'not-matched', hint: 'distance' });
	});

	it('webchecker: tryOnce answers cant-see no-hand when no frame has a hand', async () => {
		const { checker } = rig({ frames: [noHand(0), noHand(100)] });
		await checker.start();
		expect(await checker.tryOnce(matched.sign, 3000)).toEqual({ kind: 'cant-see', reason: 'no-hand' });
	});

	it('webchecker: a sign with no entry in the checker file rejects with load', async () => {
		const { checker } = rig({ frames: matched.frames });
		await checker.start();
		await expect(checker.tryOnce('sign-zz' as SignId, 3000)).rejects.toEqual(new CheckerError('load'));
	});

	it('webchecker: stop ends the eyes and the camera and goes back to loading', async () => {
		const { checker, log } = rig();
		await checker.start();
		checker.stop();
		expect(log.slice(-2)).toEqual(['eyes.stop', 'camera.stop']);
		expect(checker.state).toBe('loading');
		expect(checker.stream).toBeNull();
	});

	it('webchecker: a refused camera rejects start with refused and starts no eyes', async () => {
		const { checker, log } = rig({ cameraFails: new CheckerError('refused') });
		await expect(checker.start()).rejects.toEqual(new CheckerError('refused'));
		expect(log).not.toContain('eyes.start');
		expect(log).not.toContain('loadModels');
	});

	it('webchecker: a failed model load rejects start with load and closes the camera', async () => {
		const { checker, log } = rig({ loadFails: true });
		await expect(checker.start()).rejects.toEqual(new CheckerError('load'));
		expect(log).toContain('camera.stop');
		expect(log).not.toContain('eyes.start');
		expect(checker.state).toBe('loading');
	});

	it('webchecker: the answer never names another sign (FR-41)', async () => {
		for (const [x, frames] of [
			[matched, matched.frames],
			[lookAlike, lookAlike.frames],
			[matched, [noHand(0)]]
		] as const) {
			const { checker } = rig({ file: fileOf(x), frames });
			await checker.start();
			const a = await checker.tryOnce(x.sign, 3000);
			for (const k of Object.keys(a)) expect(['kind', 'hint', 'reason']).toContain(k);
		}
	});
});
