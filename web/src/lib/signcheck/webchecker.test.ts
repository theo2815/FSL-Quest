import { readFileSync } from 'node:fs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { SignId } from '#lib/core/ids.ts';
import type { Camera } from './camera.ts';
import type { Eyes } from './eyes.ts';
import numbersJson from '#shared/rules/numbers.json';
import { frameTest, type HandFrame, type NetChecker, type SignEntry } from './judge.ts';
import type { CheckerFile, ModelBundle } from './load.ts';
import { CheckerError, type CheckerState, type LiveCue, type LiveFrame } from './signchecker.ts';
import { STEADY_MS } from './steady.ts';
import { createWebChecker } from './webchecker.ts';

// Synthetic examples only: the real takes of S3-17 are internet-temp and never enter git (plan log 2026-12-09 later).
type Example = { name: string; input: { sign: SignId; checker: SignEntry; others: Record<string, SignEntry>; frames: HandFrame[] } };
const examples = (JSON.parse(readFileSync(new URL('../../../../shared/rules/signcheck/hold-synthetic.json', import.meta.url), 'utf8')) as { examples: Example[] })
	.examples;
const example = (name: string) => examples.find((x) => x.name === name)!.input;
const matched = example('hold-matches-inside-line-for-hold-time');
const lookAlike = example('hold-look-alike-pose-not-matched');
// Destructured: a frames member is walled inside signcheck (eslint.config.js).
const { frames: matchedTake } = matched;
const { frames: lookAlikeTake } = lookAlike;
const fileOf = (x: Example['input']): CheckerFile => ({ version: 1, signs: { ...x.others, [x.sign]: x.checker } });

// Version 3 (SC-SMARTER-2b): the shared hold cases and their checker, made hands only.
const net = JSON.parse(readFileSync(new URL('../../../../shared/rules/signcheck/v3/hold-synthetic.json', import.meta.url), 'utf8')) as {
	checker: NetChecker;
	examples: { name: string; input: { sign: SignId; frames: HandFrame[] } }[];
};
const netTake = (name: string) => {
	const { frames: take } = net.examples.find((x) => x.name === name)!.input;
	return take;
};

function rig(opts: { file?: CheckerFile | NetChecker; cameraFails?: CheckerError; saved?: boolean; loadFails?: boolean; takes?: readonly HandFrame[]; eyesStart?: () => Promise<void>; duringWait?: () => void; stats?: (readyMs: number, fps: number) => void } = {}) {
	const stream = {} as MediaStream;
	const log: string[] = [];
	const callbacks = new Set<(f: HandFrame) => void>();
	let live: MediaStream | null = null;
	const camera: Camera = {
		open() {
			log.push('camera.open');
			if (opts.cameraFails) return Promise.reject(opts.cameraFails);
			return Promise.resolve((live = stream));
		},
		get stream() {
			return live;
		},
		stop() {
			log.push('camera.stop');
			live = null;
		},
		isOn: () => live !== null,
		isAsking: () => false,
		onChange: () => () => {}
	};
	const emit = (f: HandFrame) => callbacks.forEach((cb) => cb(f));
	const eyes: Eyes = {
		async start(s) {
			log.push(s === stream ? 'eyes.start' : 'eyes.start(wrong stream)');
			await opts.eyesStart?.();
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
		stats: opts.stats,
		createCamera: () => camera,
		createEyes: () => eyes,
		modelsSaved: () => Promise.resolve(opts.saved ?? true),
		loadModels: (): Promise<ModelBundle> => {
			log.push('loadModels');
			if (opts.loadFails) return Promise.reject(new Error('checker'));
			return Promise.resolve({ hand: new Uint8Array(), checker: opts.file ?? fileOf(matched), wasmDir: '/models/wasm' });
		},
		// Each wait ends at once; the frames the test hands in come with the first one.
		wait: (ms) => {
			log.push(`wait ${ms}`);
			if (!log.slice(0, -1).some((l) => l.startsWith('wait '))) (opts.takes ?? []).forEach(emit);
			opts.duringWait?.();
			return Promise.resolve();
		}
	});
	return { checker, log, emit, stream, camera };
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
		// A second start ends the first camera and eyes before it opens again.
		await checker.start();
		expect(log.slice(3)).toEqual(['eyes.stop', 'camera.stop', 'camera.open', 'loadModels', 'eyes.start']);
	});

	it('FR-45 webchecker: downloading is true only while files not on the device load, never while the camera is asked for', async () => {
		for (const saved of [false, true]) {
			let done = () => {};
			const { checker } = rig({ saved, eyesStart: () => new Promise((r) => (done = r)) });
			expect(checker.downloading?.()).toBe(false);
			const started = checker.start();
			expect(checker.downloading?.()).toBe(false);
			await new Promise((r) => setTimeout(r));
			expect(checker.downloading?.()).toBe(!saved);
			done();
			await started;
			expect(checker.downloading?.()).toBe(false);
		}
		const { checker } = rig({ saved: false, eyesStart: () => new Promise(() => {}) });
		void checker.start().catch(() => {});
		await new Promise((r) => setTimeout(r));
		checker.stop();
		expect(checker.downloading?.()).toBe(false);
	});

	it('FR-45 webchecker: onCamera also tells that a first download began, and says nothing of it when the files are saved', async () => {
		for (const saved of [false, true]) {
			const { checker } = rig({ saved, eyesStart: () => new Promise(() => {}) });
			const told: (boolean | undefined)[] = [];
			const off = checker.onCamera?.(() => told.push(checker.downloading?.()));
			void checker.start().catch(() => {});
			await new Promise((r) => setTimeout(r));
			expect(told.includes(true)).toBe(!saved);
			off?.();
			checker.stop();
		}
	});

	it('camera-steady: a hand makes the state hands-seen, a frame that loses it changes nothing, and a hand that is gone makes it ready', async () => {
		vi.useFakeTimers();
		try {
			const { checker, emit } = rig();
			await checker.start();
			const states: CheckerState[] = [];
			checker.onState((s) => states.push(s));
			for (let i = 0; i < 5; i++) {
				emit(matchedTake[0]);
				vi.advanceTimersByTime(33);
				emit(noHand(1));
				vi.advanceTimersByTime(33);
			}
			expect(states).toEqual(['hands-seen']);
			vi.advanceTimersByTime(STEADY_MS);
			expect(states).toEqual(['hands-seen', 'ready']);
			// A stop drops a wait that still runs: a stopped checker never says ready.
			emit(matchedTake[0]);
			emit(noHand(1));
			checker.stop();
			vi.advanceTimersByTime(STEADY_MS);
			expect(states).toEqual(['hands-seen', 'ready', 'hands-seen', 'loading']);
		} finally {
			vi.useRealTimers();
		}
	});

	it('camera-steady: FR-45 a whole try with no picture ends in stopped, with the camera off, for a hold and a move sign', async () => {
		const move = fileOf(matched);
		move.signs[matched.sign] = { ...matched.checker, kind: 'move', minMove: 0.5, pathExamples: [Array.from({ length: 16 }, () => [0, 0])] };
		for (const file of [fileOf(matched), move]) {
			const { checker, log, emit } = rig({ file });
			await checker.start();
			emit(matchedTake[0]); // a picture before the try does not count
			await expect(checker.tryOnce(matched.sign, 1000)).rejects.toEqual(new CheckerError('stopped'));
			expect(log.filter((l) => l.startsWith('wait '))).toHaveLength(4); // the whole window, never sooner
			expect(log.slice(-2)).toEqual(['eyes.stop', 'camera.stop']);
			expect(checker.state).toBe('loading');
		}
	});

	it('camera-steady: FR-51 one picture in a whole try is a slow device, not a stopped one: its own reason stays', async () => {
		for (const [light, reason] of [[0.5, 'no-hand'], [0.05, 'too-dark']] as const) {
			let polls = 0;
			const r = rig({ duringWait: () => void (++polls === 4 && r.emit({ ...noHand(0), light })) });
			await r.checker.start();
			expect(await r.checker.tryOnce(matched.sign, 1000)).toEqual({ kind: 'cant-see', reason });
			expect(r.log).not.toContain('camera.stop');
		}
	});

	it('FR-40 webchecker: tryOnce collects frames for windowMs and answers matched for a saved window of the right letter', async () => {
		const { checker, log } = rig({ takes: matchedTake });
		await checker.start();
		expect(await checker.tryOnce(matched.sign, 3000)).toEqual({ kind: 'matched' });
		expect(log).toContain('wait 250');
	});

	it('webchecker: a hold sign whose good run completes early is matched long before the window ends', async () => {
		const { checker, log } = rig({ takes: matchedTake });
		await checker.start();
		expect(await checker.tryOnce(matched.sign, 8000)).toEqual({ kind: 'matched' });
		expect(log.filter((l) => l.startsWith('wait '))).toEqual(['wait 250']);
	});

	it('webchecker: a good run that spans two polls passes at the second poll, though each poll judges only the recent frames (RG-5b)', async () => {
		// Six frames (165 ms) a poll: the 300 ms run reaches holdMs only with frames of both polls.
		let polls = 0;
		const r = rig({ duringWait: () => matchedTake.slice(6 * polls, 6 * ++polls).forEach(r.emit) });
		await r.checker.start();
		expect(await r.checker.tryOnce(matched.sign, 8000)).toEqual({ kind: 'matched' });
		expect(r.log.filter((l) => l.startsWith('wait '))).toEqual(['wait 250', 'wait 250']);
	});

	it('webchecker: a hold sign that never matches waits the whole window and answers as before', async () => {
		const { checker, log } = rig({ file: fileOf(lookAlike), takes: lookAlikeTake });
		await checker.start();
		expect(await checker.tryOnce(lookAlike.sign, 1000)).toEqual({ kind: 'not-matched', hint: 'distance' });
		expect(log.filter((l) => l.startsWith('wait '))).toEqual(['wait 250', 'wait 250', 'wait 250', 'wait 250']);
	});

	it('webchecker: a move sign is not resolved early', async () => {
		const file = fileOf(matched);
		const pathExamples = [Array.from({ length: 16 }, () => [0, 0])];
		file.signs[matched.sign] = { ...matched.checker, kind: 'move', minMove: 0.5, pathExamples };
		const { checker, log } = rig({ file, takes: matchedTake });
		await checker.start();
		await checker.tryOnce(matched.sign, 8000);
		// Never judged early: every step of the whole window is waited.
		expect(log.filter((l) => l.startsWith('wait '))).toEqual(Array(32).fill('wait 250'));
	});

	it('webchecker: a camera that ends by itself mid-try ends the try at once, not after the window', async () => {
		const ended = rig({ file: fileOf(lookAlike), takes: lookAlikeTake, duringWait: () => ended.camera.stop() });
		await ended.checker.start();
		await expect(ended.checker.tryOnce(lookAlike.sign, 8000)).rejects.toEqual(new CheckerError('stopped'));
		expect(ended.log.filter((l) => l.startsWith('wait '))).toEqual(['wait 250']);
	});

	it('webchecker: a hold sign whose look-alike has no entry ends in load, not an early answer', async () => {
		const file = fileOf(lookAlike);
		const { checker } = rig({ file, takes: lookAlikeTake });
		await checker.start();
		for (const k of lookAlike.checker.lookAlikes) delete file.signs[k];
		await expect(checker.tryOnce(lookAlike.sign, 1000)).rejects.toEqual(new CheckerError('load'));
	});

	it('webchecker: a missing look-alike on a try with a usable frame rejects with load, never matched (LH-1 refused)', async () => {
		const file = fileOf(matched);
		const { checker, log } = rig({ file, takes: matchedTake });
		await checker.start();
		for (const k of matched.checker.lookAlikes) delete file.signs[k];
		await expect(checker.tryOnce(matched.sign, 1000)).rejects.toEqual(new CheckerError('load'));
		// The throw is kept, not mistaken for a pass: the whole window is waited, as before.
		expect(log.filter((l) => l.startsWith('wait '))).toEqual(['wait 250', 'wait 250', 'wait 250', 'wait 250']);
	});

	it('webchecker: a missing look-alike on a try with no usable frame still answers cant-see', async () => {
		const file = fileOf(matched);
		const { checker } = rig({ file, takes: [noHand(0), noHand(100)] });
		await checker.start();
		for (const k of matched.checker.lookAlikes) delete file.signs[k];
		expect(await checker.tryOnce(matched.sign, 1000)).toEqual({ kind: 'cant-see', reason: 'no-hand' });
	});

	it('webchecker: a frame that comes after the passing poll does not change a matched answer', async () => {
		const r = rig({ takes: matchedTake, duringWait: () => r.emit(noHand(400)) });
		await r.checker.start();
		expect(await r.checker.tryOnce(matched.sign, 8000)).toEqual({ kind: 'matched' });
	});

	it('webchecker: two tries at once each get every frame', async () => {
		const { checker, emit } = rig();
		await checker.start();
		const tries = [checker.tryOnce(matched.sign, 1000), checker.tryOnce(matched.sign, 1000)];
		matchedTake.forEach(emit); // after both tries began, before their first poll
		expect(await Promise.all(tries)).toEqual([{ kind: 'matched' }, { kind: 'matched' }]);
	});

	it('FR-40 webchecker: tryOnce answers not-matched for a saved window of another letter', async () => {
		const { checker } = rig({ file: fileOf(lookAlike), takes: lookAlikeTake });
		await checker.start();
		expect(await checker.tryOnce(lookAlike.sign, 3000)).toEqual({ kind: 'not-matched', hint: 'distance' });
	});

	it('webchecker: tryOnce answers cant-see no-hand when no frame has a hand', async () => {
		const { checker } = rig({ takes: [noHand(0), noHand(100)] });
		await checker.start();
		expect(await checker.tryOnce(matched.sign, 3000)).toEqual({ kind: 'cant-see', reason: 'no-hand' });
	});

	it('webchecker: a sign with no entry in the checker file rejects with load', async () => {
		const { checker } = rig({ takes: matchedTake });
		// Before start there is no file at all: the same refusal.
		await expect(checker.tryOnce(matched.sign, 3000)).rejects.toEqual(new CheckerError('load'));
		await checker.start();
		await expect(checker.tryOnce('sign-zz', 3000)).rejects.toEqual(new CheckerError('load'));
	});

	it('webchecker: stop ends the eyes and the camera and goes back to loading', async () => {
		const { checker, log } = rig();
		await checker.start();
		checker.stop();
		expect(log.slice(-2)).toEqual(['eyes.stop', 'camera.stop']);
		expect(checker.state).toBe('loading');
		expect(checker.stream).toBeNull();
		// A stop (a skip) while the eyes start, whose video then fails, is reported as stopped, not as a failed load.
		const late = rig({
			eyesStart: () => {
				late.checker.stop();
				return Promise.reject(new Error('load'));
			}
		});
		await expect(late.checker.start()).rejects.toEqual(new CheckerError('stopped'));
		expect(late.log).toContain('camera.stop');
		// A stop during a try, and a camera that ended by itself during a try (pagehide, track ended, permission taken back).
		const skipped = rig({ takes: matchedTake, duringWait: () => skipped.checker.stop() });
		await skipped.checker.start();
		await expect(skipped.checker.tryOnce(matched.sign, 3000)).rejects.toEqual(new CheckerError('stopped'));
		const ended = rig({ takes: matchedTake, duringWait: () => ended.camera.stop() });
		await ended.checker.start();
		await expect(ended.checker.tryOnce(matched.sign, 3000)).rejects.toEqual(new CheckerError('stopped'));
		expect(ended.log).toContain('eyes.stop');
		expect(ended.checker.state).toBe('loading');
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
		// A checker file whose look-alike is no own entry (here a prototype member's name) is a failed load too.
		const file = fileOf(matched);
		file.signs[matched.sign] = { ...matched.checker, lookAlikes: ['constructor'] };
		const broken = rig({ file });
		await expect(broken.checker.start()).rejects.toEqual(new CheckerError('load'));
		expect(broken.log).toContain('camera.stop');
	});

	it('webchecker: a checker file with an unsupported version, a number that is not finite or a list of the wrong size fails the load (RG-5)', async () => {
		const { checker: e } = matched;
		const move = example('hold-matches-inside-line-for-hold-time').checker;
		const path = Array.from({ length: 16 }, () => [0, 0]);
		const cases: [string, (f: CheckerFile) => void][] = [
			['version 99', (f) => ((f as { version: number }).version = 99)],
			['an infinite passLine', (f) => (f.signs[matched.sign] = { ...e, passLine: Infinity })],
			['a gap that is not a number', (f) => (f.signs[matched.sign] = { ...e, gap: NaN })],
			['a holdMs under 0', (f) => (f.signs[matched.sign] = { ...e, holdMs: -1 })],
			['a hold sign with holdMs 0 (one frame would pass)', (f) => (f.signs[matched.sign] = { ...e, holdMs: 0 })],
			['a hold sign with a minMove', (f) => (f.signs[matched.sign] = { ...e, minMove: 0.5 })],
			['an unknown kind', (f) => (f.signs[matched.sign] = { ...e, kind: 'wave' as 'hold' })],
			['no example', (f) => (f.signs[matched.sign] = { ...e, examples: [] })],
			['an example of 62 numbers', (f) => (f.signs[matched.sign] = { ...e, examples: [e.examples[0].slice(1)] })],
			['an example holding a string', (f) => (f.signs[matched.sign] = { ...e, examples: [[...e.examples[0].slice(1), '0' as unknown as number]] })],
			['a move with a 15-point path', (f) => (f.signs['sign-j'] = { ...move, kind: 'move', minMove: 0.5, pathExamples: [path.slice(1)] })],
			['a move with no minMove', (f) => (f.signs['sign-j'] = { ...move, kind: 'move', pathExamples: [path] })]
		];
		for (const [what, change] of cases) {
			const file = structuredClone(fileOf(matched));
			change(file);
			const { checker, log } = rig({ file });
			await expect(checker.start(), what).rejects.toEqual(new CheckerError('load'));
			expect(log, what).toContain('camera.stop');
		}
		const ok = structuredClone(fileOf(matched));
		ok.signs['sign-j'] = { ...move, kind: 'move', minMove: 0.5, pathExamples: [path] };
		await expect(rig({ file: ok }).checker.start()).resolves.toBeUndefined();
	});

	it('webchecker: a version 2 file needs spread and depthWeight on every entry, and a version 1 file neither (RG-5b)', async () => {
		const ones = (k: number) => Array.from({ length: k }, () => 1);
		const v2 = (f: CheckerFile): CheckerFile => ({
			version: 2,
			signs: Object.fromEntries(Object.entries(f.signs).map(([id, x]) => [id, { ...x, spread: ones(63), depthWeight: 0 }]))
		});
		const ok = v2(fileOf(matched));
		await expect(rig({ file: ok }).checker.start()).resolves.toBeUndefined();
		const at = (f: CheckerFile) => f.signs[matched.sign];
		const cases: [string, (f: CheckerFile) => void][] = [
			['a version 2 entry with no spread', (f) => delete at(f).spread],
			['a version 2 entry with no depthWeight', (f) => delete at(f).depthWeight],
			['a spread of 62 numbers', (f) => (at(f).spread = ones(62))],
			['a spread of 0', (f) => (at(f).spread = [0, ...ones(62)])],
			['a spread of Infinity', (f) => (at(f).spread = [Infinity, ...ones(62)])],
			['a spread under 1e-6 (its weight would overflow)', (f) => (at(f).spread = [1e-320, ...ones(62)])],
			['a depthWeight over 1', (f) => (at(f).depthWeight = 2)],
			['a depthWeight under 0', (f) => (at(f).depthWeight = -1)],
			['a depthWeight NaN', (f) => (at(f).depthWeight = NaN)],
			['a version 1 entry with spread', (f) => ((f as { version: number }).version = 1)]
		];
		for (const [what, change] of cases) {
			const file = structuredClone(ok);
			change(file);
			const { checker, log } = rig({ file });
			await expect(checker.start(), what).rejects.toEqual(new CheckerError('load'));
			expect(log, what).toContain('camera.stop');
		}
	});

	it('webchecker: a version 3 file starts, and a broken one fails the load and closes the camera (SC-SMARTER-2b)', async () => {
		await expect(rig({ file: net.checker }).checker.start()).resolves.toBeUndefined();
		const cases: [string, (f: NetChecker) => void][] = [
			['another field', (f) => Object.assign(f, { signs: {} })],
			['a missing field', (f) => delete (f as Partial<NetChecker>).mean],
			['one letter only', (f) => ((f.letters.length = 1), (f.output.weights.length = 1), (f.output.bias.length = 1))],
			['a letter twice', (f) => (f.letters[1] = f.letters[0])],
			['a letter that is no sign id', (f) => (f.letters[0] = '__proto__')],
			['a letter that is no text', (f) => (f.letters[0] = 1 as unknown as string)],
			['a mean of 80 numbers', (f) => f.mean.pop()],
			['a mean that is not finite', (f) => (f.mean[0] = Infinity)],
			['a spread of 82 numbers', (f) => f.spread.push(1)],
			['a spread under 1e-6', (f) => (f.spread[0] = 1e-7)],
			['hidden is a list', (f) => (f.hidden = [] as unknown as NetChecker['hidden'])],
			['another field in hidden', (f) => Object.assign(f.hidden, { more: 1 })],
			['no hidden unit', (f) => (f.hidden = { weights: [], bias: [] })],
			['a hidden row of 80 numbers', (f) => f.hidden.weights[0].pop()],
			['a hidden weight that is text', (f) => (f.hidden.weights[0][0] = '0' as unknown as number)],
			['a hidden bias missing', (f) => f.hidden.bias.pop()],
			['an output row missing', (f) => f.output.weights.pop()],
			['an output row too long', (f) => f.output.weights[0].push(0)],
			['an output bias too many', (f) => f.output.bias.push(0)],
			['an output bias NaN', (f) => (f.output.bias[0] = NaN)],
			['a pass line under 0.5', (f) => (f.passLine = 0.49)],
			['a pass line over 1', (f) => (f.passLine = 1.01)],
			['a missing hold', (f) => (f.hold = null as unknown as NetChecker['hold'])],
			['another field in hold', (f) => Object.assign(f.hold, { more: 1 })],
			['a holdMs of 0', (f) => (f.hold.holdMs = 0)],
			['a forgiveMs of 0', (f) => (f.hold.forgiveMs = 0)],
			['an endless forgiveMs', (f) => (f.hold.forgiveMs = Infinity)],
			['a minGood of 0', (f) => (f.hold.minGood = 0)],
			['a minGood of 1.5', (f) => (f.hold.minGood = 1.5)],
			['a goodShare of 0', (f) => (f.hold.goodShare = 0)],
			['a goodShare over 1', (f) => (f.hold.goodShare = 1.1)],
			['a leadMs of 0', (f) => (f.hold.leadMs = 0)],
			['a leadMs of over 10 seconds', (f) => (f.hold.leadMs = 10001)],
			['version 4', (f) => ((f as { version: number }).version = 4)]
		];
		for (const [what, change] of cases) {
			const file = structuredClone(net.checker);
			change(file);
			const { checker, log } = rig({ file });
			await expect(checker.start(), what).rejects.toEqual(new CheckerError('load'));
			expect(log, what).toContain('camera.stop');
		}
	});

	it('webchecker: a file with moving signs starts and judges them, and a broken moves part fails the load (SC-ALPHABET-1)', async () => {
		const moving = JSON.parse(readFileSync(new URL('../../../../shared/rules/signcheck/v3/move-synthetic.json', import.meta.url), 'utf8')) as typeof net;
		for (const [name, kind] of [
			['v3-move-matches-at-15-a-second', 'matched'],
			['v3-move-holding-still-does-not-match', 'not-matched']
		] as const) {
			const { frames: take } = moving.examples.find((x) => x.name === name)!.input;
			let polls = 0;
			const r = rig({ file: moving.checker, duringWait: () => take.slice(8 * polls, 8 * ++polls).forEach(r.emit) });
			await r.checker.start();
			const [said, trails]: [LiveCue['say'][], number[]] = [[], []];
			const feed = r.checker.openLive();
			feed.onCue((c) => said.push(c.say));
			feed.onFrame((f) => trails.push(f.trail?.length ?? 0));
			expect((await r.checker.tryOnce('sign-j', 3000)).kind, name).toBe(kind);
			expect([said.includes('move'), said.includes('hold')], name).toEqual([kind === 'matched', false]);
			expect(Math.max(...trails), name).toBeGreaterThan(1);
			await expect(r.checker.tryOnce('sign-b', 250), 'no entry').rejects.toEqual(new CheckerError('load'));
		}
		type Moves = NonNullable<NetChecker['moves']>;
		const cases: [string, (m: Moves, f: NetChecker) => void][] = [
			['moves is null', (_, f) => (f.moves = null as unknown as Moves)],
			['another field', (m) => Object.assign(m, { more: 1 })],
			['a missing field', (m) => delete (m as Partial<Moves>).gapMs],
			['no time to read', (m) => (m.maxMs = 0)],
			['a time over 10 seconds', (m) => (m.maxMs = 10001)],
			['a step of 0', (m) => (m.step = 0)],
			['a cost over 1', (m) => (m.cost = 1.1)],
			['no rest', (m) => (m.restMs = 0)],
			['a largest move that is missing', (m) => delete (m as Partial<Moves>).maxMove],
			['an endless way before the move', (m) => (m.maxBefore = Infinity)],
			['a share of 0', (m) => (m.signs[0].minShare[1] = 0)],
			['a share over 1', (m) => (m.signs[0].minShare[1] = 1.1)],
			['two shares', (m) => m.signs[0].minShare.pop()],
			['a match over 1', (m) => (m.signs[0].minCos = 1.1)],
			['an endless gap', (m) => (m.gapMs = Infinity)],
			['a move of no size', (m) => (m.minMove = 0)],
			['a hand line of 0', (m) => (m.handLine = 0)],
			['a hand line over 1', (m) => (m.handLine = 1.1)],
			['no sign', (m) => (m.signs = [])],
			['a sign twice', (m) => (m.signs[1].sign = m.signs[0].sign)],
			['a sign that is also a letter', (m, f) => (m.signs[0].sign = f.letters[0])],
			['a sign that is no sign id', (m) => (m.signs[0].sign = '__proto__')],
			['another field in a sign', (m) => Object.assign(m.signs[0], { more: 1 })],
			['point 21 of the hand', (m) => (m.signs[0].point = 21)],
			['half a point', (m) => (m.signs[0].point = 0.5)],
			['two strokes', (m) => m.signs[0].strokes.pop()],
			['a stroke of 3 numbers', (m) => m.signs[0].strokes[0].push(0)],
			['a stroke that is not finite', (m) => (m.signs[0].strokes[0][0] = NaN)],
			['a stroke of length 2', (m) => (m.signs[0].strokes[0] = [2, 0])],
			['a bend over 1', (m) => (m.signs[0].minBend[1] = 1.1)],
			['one bend', (m) => m.signs[0].minBend.pop()],
			['a palm that is not finite', (m) => (m.signs[0].minPalm = NaN)],
			['an endless pass line', (m) => (m.signs[0].passLine = Infinity)],
			['a hand of 34 weights', (m) => m.signs[0].hand.weights.pop()],
			['a hand bias missing', (m) => delete (m.signs[0].hand as Partial<Moves['signs'][number]['hand']>).bias]
		];
		for (const [what, change] of cases) {
			const file = structuredClone(moving.checker);
			change(file.moves!, file);
			await expect(rig({ file }).checker.start(), what).rejects.toEqual(new CheckerError('load'));
		}
	});

	it('webchecker: a version 3 hold passes over a forgiven gap at the poll it completes, and the ring agrees (SC-SMARTER-2b)', async () => {
		for (const [name, kind] of [
			['v3-hold-short-gap-of-no-hand-forgiven', 'matched'],
			['v3-hold-under-75-percent-good', 'not-matched']
		] as const) {
			const take = netTake(name);
			let polls = 0;
			const r = rig({ file: net.checker, duringWait: () => take.slice(8 * polls, 8 * ++polls).forEach(r.emit) });
			await r.checker.start();
			const got: LiveFrame[] = [];
			r.checker.openLive().onFrame((f) => got.push(f));
			expect((await r.checker.tryOnce('sign-y', 3000)).kind, name).toBe(kind);
			// The first frame starts the run; no later one drops the ring, and only a pass fills it.
			expect(got.slice(1).every((f) => f.ring > 0), name).toBe(true);
			expect(got.some((f) => f.ring === 1), name).toBe(kind === 'matched');
			expect(r.log.filter((l) => l.startsWith('wait ')).length, name).toBe(kind === 'matched' ? Math.ceil(take.length / 8) : 12);
		}
	});

	it('webchecker: the ring waits just short of full until the letter leads the last two seconds (SC-STILL-1)', async () => {
		const lead = JSON.parse(readFileSync(new URL('../../../../shared/rules/signcheck/v3/lead-synthetic.json', import.meta.url), 'utf8')) as typeof net;
		const { frames: take } = lead.examples.find((e) => e.name === 'v3-lead-after-another-letter')!.input;
		let polls = 0;
		const r = rig({ file: lead.checker, duringWait: () => take.slice(8 * polls, 8 * ++polls).forEach(r.emit) });
		await r.checker.start();
		const got: LiveFrame[] = [];
		r.checker.openLive().onFrame((f) => got.push(f));
		expect((await r.checker.tryOnce('sign-y', 4000)).kind).toBe('matched');
		// Held from frame 13 on: 700 ms are over at frame 20, and it leads at frame 23.
		expect(got.slice(20, 23).map((f) => f.ring)).toEqual([0.95, 0.95, 0.95]);
		expect(got[23].ring).toBe(1);
	});

	it('webchecker: a letter the version 3 file does not hold rejects with load, never a pass (SC-SMARTER-2b)', async () => {
		const { checker } = rig({ file: net.checker, takes: netTake('v3-hold-30-frames-a-second') });
		await checker.start();
		for (const sign of ['sign-e', 'constructor']) await expect(checker.tryOnce(sign, 1000)).rejects.toEqual(new CheckerError('load'));
	});

	it('webchecker: the answer never names another sign (FR-41)', async () => {
		for (const [x, takes] of [
			[matched, matchedTake],
			[lookAlike, lookAlikeTake],
			[matched, [noHand(0)]]
		] as const) {
			const { checker } = rig({ file: fileOf(x), takes });
			await checker.start();
			const a = await checker.tryOnce(x.sign, 3000);
			for (const k of Object.keys(a)) expect(['kind', 'hint', 'reason']).toContain(k);
		}
	});

	// A tryOnce with the frames of a take handed in six a poll, so a pass lands on a later poll; with no feed, an open
	// feed, or a feed whose subscribers throw (F-488).
	async function tryWith(x: Example['input'], take: readonly HandFrame[], feed: 'none' | 'open' | 'throws') {
		let polls = 0;
		const r = rig({ file: fileOf(x), duringWait: () => take.slice(6 * polls, 6 * ++polls).forEach(r.emit) });
		await r.checker.start();
		if (feed !== 'none') {
			const f = r.checker.openLive();
			const cb = () => {
				if (feed === 'throws') throw new Error('a broken screen');
			};
			f.onFrame(cb);
			f.onCue(cb);
		}
		const answer = await r.checker.tryOnce(x.sign, 3000);
		return { answer, polls: r.log.filter((l) => l.startsWith('wait ')) };
	}

	it('webchecker: tryOnce gives the same answer at the same poll with no feed, an open feed and a throwing one (F-488)', async () => {
		for (const [x, take] of [
			[matched, matchedTake],
			[lookAlike, lookAlikeTake]
		] as const) {
			const none = await tryWith(x, take, 'none');
			expect(await tryWith(x, take, 'open')).toEqual(none);
			expect(await tryWith(x, take, 'throws')).toEqual(none);
		}
		expect((await tryWith(matched, matchedTake, 'none')).polls.length).toBeGreaterThan(1);
	});

	it("webchecker: the live feed gets every frame, matching by the try's own marks, the ring full at the pass, nothing outside a try", async () => {
		const { checker, emit } = rig({ takes: matchedTake });
		await checker.start();
		const got: LiveFrame[] = [];
		checker.openLive().onFrame((f) => got.push(f));
		emit(matchedTake[0]);
		expect(got).toEqual([{ hand: matchedTake[0].hands[0].points, aspect: matchedTake[0].aspect ?? 1, matching: false, ring: 0 }]);
		expect(await checker.tryOnce(matched.sign, 3000)).toEqual({ kind: 'matched' });
		const inTry = got.slice(1);
		const marks = matchedTake.map(frameTest(matched.checker, numbersJson.signCheck, matched.others));
		expect(inTry.map((f) => f.matching)).toEqual(marks.map((m) => m.good));
		expect(inTry.at(-1)?.ring).toBe(1);
		emit(matchedTake[0]);
		expect(got.at(-1)).toMatchObject({ matching: false, ring: 0 });
	});

	it('webchecker: stop closes every live feed, so a restarted camera never calls an old screen (F-494)', async () => {
		const { checker, emit } = rig();
		await checker.start();
		const got: LiveFrame[] = [];
		checker.openLive().onFrame((f) => got.push(f));
		checker.stop();
		await checker.start();
		emit(matchedTake[0]);
		expect(got).toEqual([]);
	});
});

describe('webchecker: the speed numbers of a camera step (fslq-stats)', () => {
	afterEach(() => vi.restoreAllMocks());
	// The clock is moved by hand; each step's numbers land in `said`.
	const timed = (opts: Parameters<typeof rig>[0] = {}) => {
		const clock = { ms: 1_000 };
		vi.spyOn(performance, 'now').mockImplementation(() => clock.ms);
		const said: [number, number][] = [];
		return { clock, said, ...rig({ ...opts, stats: (readyMs, fps) => said.push([readyMs, fps]) }) };
	};

	it('counts from asking for the camera to the first checked frame, and the frames a second after it, once a step', async () => {
		const { clock, said, checker, emit } = timed();
		await checker.start();
		clock.ms = 1_812.4;
		emit(noHand(0));
		for (let i = 1; i <= 30; i++) emit(noHand(i));
		clock.ms = 3_812.4;
		expect(said).toEqual([]);
		checker.stop();
		checker.stop();
		expect(said).toEqual([[812, 15]]);
		// The next step starts its own count.
		await checker.start();
		checker.stop();
		expect(said[1]).toEqual([-1, 0]);
	});

	it('a step with no frame, or whose camera never opened, says -1 and 0; one frame has no rate', async () => {
		const refused = timed({ cameraFails: new CheckerError('refused') });
		await expect(refused.checker.start()).rejects.toThrow('refused');
		expect(refused.said).toEqual([[-1, 0]]);
		const one = timed();
		await one.checker.start();
		one.emit(noHand(0));
		one.checker.stop();
		expect(one.said).toEqual([[0, 0]]);
	});

	it('a stop with no step says nothing', () => {
		const { said, checker } = timed();
		checker.stop();
		expect(said).toEqual([]);
	});
});
