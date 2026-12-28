import { readdirSync, readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import type { Numbers } from '#lib/core/numbers.ts';
import {
	answerFromMarks,
	entriesOf,
	frameTest,
	HOLD_START,
	holdOf,
	holdStep,
	judge,
	netFeatures,
	netScores,
	normalize,
	pathFromFrames,
	stepHold,
	type FrameMark,
	type HandFrame,
	type HandPoint,
	type NetChecker,
	type Others,
	type SignEntry
} from './judge.ts';

type Example = {
	name: string;
	input: { op?: 'judge' | 'features' | 'frames'; sign: string; checker?: SignEntry; others?: Others; frames: HandFrame[] };
	expect: {
		answer?: string;
		reason?: string;
		hint?: string;
		features?: number[];
		usable?: boolean[];
		good?: boolean[];
		passedAt?: number | null;
	};
};

const folder = new URL('../../../../shared/rules/signcheck/', import.meta.url);
const n = (JSON.parse(readFileSync(new URL('../../../../shared/rules/numbers.json', import.meta.url), 'utf8')) as Numbers).signCheck;
const files = readdirSync(folder)
	.filter((f) => f.endsWith('.json') && !f.endsWith('.hands.json'))
	.sort()
	.map((f) => ({ file: f, examples: (JSON.parse(readFileSync(new URL(f, folder), 'utf8')) as { examples: Example[] }).examples }));
const judged = files.flatMap(({ examples }) => examples.filter((x) => x.input.op !== 'features'));
// The run over a try's marks, as the poll steps it.
const runOver = (marks: readonly FrameMark[], holdMs: number) => marks.reduce((run, m) => holdStep(run, m, holdMs), HOLD_START);

// Version 3 (SC-SMARTER-2b): the cases of v3/, one checker a file. A folder that is gone throws here, and the last test
// of its block fails when a case did not run or a folder here is read by nobody.
type NetExample = { name: string; input: { op: 'judge' | 'features' | 'scores' | 'frames'; sign: string; frames: HandFrame[] }; expect: Example['expect'] & { scores?: number[] } };
const v3 = new URL('v3/', folder);
const netFiles = readdirSync(v3)
	.filter((f) => f.endsWith('.json'))
	.sort()
	.map((f) => ({ file: `v3/${f}`, ...(JSON.parse(readFileSync(new URL(f, v3), 'utf8')) as { checker: NetChecker; examples: NetExample[] }) }));
const find = (name: string) => judged.find((x) => x.name === name)!;

describe('signcheck examples', () => {
	for (const { file, examples } of files) {
		for (const x of examples) {
			it(`${file}: ${x.name}`, () => {
				const { op, checker, others, frames } = x.input;
				if (op === 'features') {
					const got = normalize(frames);
					expect(got.length).toBe(x.expect.features!.length);
					got.forEach((v, i) => expect(Math.abs(v - x.expect.features![i])).toBeLessThanOrEqual(1e-9));
					return;
				}
				if (op === 'frames') {
					const marks = frames.map(frameTest(checker!, n, others));
					expect(marks.map((m) => m.usable)).toEqual(x.expect.usable);
					expect(marks.map((m) => m.good)).toEqual(x.expect.good);
					expect(runOver(marks, checker!.holdMs).passedAt).toBe(x.expect.passedAt);
					return;
				}
				const a = judge(checker!, frames, n, others);
				expect(a.kind).toBe(x.expect.answer);
				if (a.kind === 'cant-see') expect(a.reason).toBe(x.expect.reason);
				if (a.kind === 'not-matched') expect(a.hint).toBe(x.expect.hint);
			});
		}
	}
});

describe('signcheck version 3 examples', () => {
	const ran: string[] = [];
	const close = (got: readonly number[], want: readonly number[], limit: number) => {
		expect(got.length).toBe(want.length);
		got.forEach((v, i) => expect(Math.abs(v - want[i]), `number ${i}`).toBeLessThanOrEqual(limit));
	};
	for (const { file, checker, examples } of netFiles) {
		const entries = entriesOf(checker);
		for (const x of examples) {
			it(`${file}: ${x.name}`, () => {
				const { op, sign, frames: take } = x.input;
				if (op === 'features') close(netFeatures(take[0])!, x.expect.features!, 1e-9);
				else if (op === 'scores') close(netScores(checker, netFeatures(take[0])!), x.expect.scores!, 1e-6);
				else if (op === 'frames') {
					const marks = take.map(frameTest(entries[sign], n, entries));
					const { passedAt } = marks.reduce((run, m) => stepHold(run, m, holdOf(entries[sign])), HOLD_START);
					expect({ usable: marks.map((m) => m.usable), good: marks.map((m) => m.good), passedAt }).toEqual(x.expect);
				} else {
					const { kind, ...why } = judge(entries[sign], take, n, entries);
					expect({ answer: kind, ...why }).toEqual(x.expect);
				}
				ran.push(op);
			});
		}
	}

	it('every version 3 case ran, with all four ops, and no folder of cases is skipped', () => {
		expect(ran.length).toBe(netFiles.reduce((sum, f) => sum + f.examples.length, 0));
		expect(ran.length).toBeGreaterThanOrEqual(65);
		expect([...new Set(ran)].sort()).toEqual(['features', 'frames', 'judge', 'scores']);
		const folders = readdirSync(folder, { withFileTypes: true }).filter((d) => d.isDirectory());
		expect(folders.map((d) => d.name)).toEqual(['v3']);
	});
});

describe('judge', () => {
	it('judge: the source of judge.ts names no browser, node or android thing', () => {
		for (const f of ['judge.ts', 'features.ts']) {
			let src: string;
			try {
				src = readFileSync(new URL(f, import.meta.url), 'utf8');
			} catch {
				continue;
			}
			const code = src.replace(/\/\*[\s\S]*?\*\//g, '').replace(/\/\/.*$/gm, '');
			for (const word of ['window', 'document', 'navigator', 'fetch', 'postMessage', 'node:', 'android']) {
				expect(code, `${f} names ${word}`).not.toContain(word);
			}
			for (const line of code.split('\n').filter((l) => /^\s*import\b/.test(l))) {
				const ok = /^\s*import type\b/.test(line) || /from '(\.\/features\.ts|\.\/signchecker\.ts|#lib\/core\/ids\.ts)'/.test(line);
				expect(ok, `${f}: ${line}`).toBe(true);
			}
		}
	});

	it('judge: every answer is only a kind, a hint or a reason from the closed lists (FR-41)', () => {
		expect(judged.length).toBeGreaterThan(0);
		for (const { input } of judged) {
			const { checker, others, frames } = input;
			const a = judge(checker!, frames, n, others) as Record<string, unknown>;
			for (const k of Object.keys(a)) expect(['kind', 'hint', 'reason']).toContain(k);
			expect(['matched', 'not-matched', 'cant-see']).toContain(a.kind);
			if ('hint' in a) expect(['light', 'distance', 'slower', 'move']).toContain(a.hint);
			if ('reason' in a) expect(['no-hand', 'partly-out', 'too-dark', 'too-far']).toContain(a.reason);
		}
	});

	it('netFeatures: a hand leaned back in depth keeps its angles and lengths, measured in 3D (version 3)', () => {
		const { frames: take } = netFiles.flatMap((f) => f.examples).find((x) => x.name === 'v3-features-right-hand')!.input;
		const flat: HandFrame = { ...take[0], aspect: 1 };
		const [, y0, z0] = flat.hands[0].points[0];
		const [cos, sin] = [Math.cos(0.6), Math.sin(0.6)];
		const lean = ([x, y, z]: HandPoint): HandPoint => [x, y0 + (y - y0) * cos - (z - z0) * sin, z0 + (y - y0) * sin + (z - z0) * cos];
		const leaned = netFeatures({ ...flat, hands: flat.hands.map((h) => ({ ...h, points: h.points.map(lean) })) })!;
		const before = netFeatures(flat)!;
		for (let i = 40; i < 75; i++) expect(Math.abs(leaned[i] - before[i]), `number ${i}`).toBeLessThanOrEqual(1e-9);
		expect(Math.hypot(...leaned.slice(75, 78))).toBeCloseTo(1, 9);
	});

	it('a frame whose depth is no number cannot be used, for a held letter or a move, and the rest of the try still counts (version 3)', () => {
		const { checker, examples } = netFiles.find((f) => f.file === 'v3/move-synthetic.json')!;
		const { frames: take } = structuredClone(examples.find((x) => x.name === 'v3-move-matches-at-15-a-second')!.input);
		take[8].hands[0].points[5][2] = NaN;
		take[9].hands[0].points[5][2] = Infinity;
		for (const sign of ['sign-j', 'sign-y']) {
			const marks = take.map(frameTest(entriesOf(checker)[sign], n));
			expect(marks.flatMap((m, i) => (m.usable ? [] : [i]))).toEqual([8, 9]);
		}
		expect(judge(entriesOf(checker)['sign-j'], take, n)).toEqual({ kind: 'matched' });
	});

	it('netScores: sums past 30 count as 30, so two letters the net is that sure of tie (version 3)', () => {
		const zeros = (k: number) => Array.from({ length: k }, () => 0);
		const { checker } = netFiles[0];
		const sure = { ...checker, output: { weights: checker.letters.map(() => zeros(checker.hidden.bias.length)), bias: checker.letters.map((_, k) => 31 + 4 * k) } };
		const scores = netScores(sure, zeros(81));
		expect(new Set(scores).size).toBe(1);
	});

	it('judge: a look-alike with no entry throws', () => {
		const { checker, others: all, frames } = find('hold-matches-inside-line-for-hold-time').input;
		const others = { ...all };
		delete others['sign-b'];
		expect(() => judge(checker!, frames, n, others)).toThrow('no entry for look-alike sign-b');
	});

	it('judge: a hold sign answers the same as the per-frame path on every hold example (F-461)', () => {
		const holds = files
			.filter(({ file }) => ['hold-synthetic.json', 'reasons-synthetic.json', 'frames-synthetic.json'].includes(file))
			.flatMap(({ examples }) => examples.filter((x) => x.input.op !== 'features' && x.input.checker!.kind === 'hold'));
		expect(holds.length).toBeGreaterThan(30);
		for (const { name, input } of holds) {
			const { checker, others, frames } = input;
			const marks = frames.map(frameTest(checker!, n, others));
			expect(answerFromMarks(checker!, frames, marks, n), name).toEqual(judge(checker!, frames, n, others));
		}
	});

	it('holdStep: a pass is kept, and only a good frame starts or carries a run', () => {
		const mark = (t: number, good: boolean): FrameMark => ({ t, light: 0.6, usable: true, good });
		const passed = runOver([mark(0, true), mark(100, true), mark(300, true)], 300);
		expect(passed).toEqual({ start: 0, anyGood: true, passedAt: 300 });
		expect(holdStep(passed, mark(400, false), 300)).toEqual(passed);
		expect(runOver([mark(0, true), mark(100, false), mark(200, true), mark(400, true)], 300)).toEqual({ start: 200, anyGood: true, passedAt: null });
		expect(runOver([mark(0, false)], 300)).toEqual(HOLD_START);
	});

	it('frameTest: a missing look-alike throws only when a usable frame is tested', () => {
		const { checker, others: all, frames: take } = find('hold-matches-inside-line-for-hold-time').input;
		const others = { ...all };
		delete others['sign-b'];
		const test = frameTest(checker!, n, others);
		expect(test({ t: 0, light: 0.6, hands: [] })).toEqual({ t: 0, light: 0.6, usable: false, good: false });
		expect(() => test(take[0])).toThrow('no entry for look-alike sign-b');
	});

	it('pathFromFrames: left-hand J path matches mirrored right-hand J path', () => {
		const { frames: rightFrames } = find('move-j-matches').input;
		const { frames: leftFrames } = find('move-j-left-hand-matches').input;
		const right = pathFromFrames(rightFrames);
		const left = pathFromFrames(leftFrames);
		expect(right.length).toBe(16);
		expect(left.length).toBe(16);
		right.forEach((p, i) => p.forEach((v, j) => expect(Math.abs(v - left[i][j])).toBeLessThanOrEqual(1e-9)));
	});
});
