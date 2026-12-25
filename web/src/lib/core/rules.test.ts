import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import type { Numbers } from './numbers.ts';
import { compared, registry, runExamples, type RuleIndex, type RuleFile } from './testkit.ts';

// The shared rule examples both apps must pass (shared/rules/index.json, NFR-52).
const read = (file: string): unknown =>
	JSON.parse(readFileSync(new URL(`../../../../shared/rules/${file}`, import.meta.url), 'utf-8'));
const index = read('index.json') as RuleIndex;
const numbers = read(index.numbers) as Numbers;
const rows = index.rules
	.filter((r) => r.apps.includes('web'))
	.flatMap((r) => (read(r.file) as RuleFile).examples.map((e) => ({ id: r.id, ...e })));

describe('FR-36 FR-55 FR-57 NFR-52 shared rule examples', () => {
	it.each(rows)('rule $id: $name', (x) => {
		expect(compared(x.id, registry[x.id](x.input, numbers), x.expect)).toEqual(x.expect);
	});
});

// The runner itself, on a planted index and planted rule files, never the real ones.
describe('runner', () => {
	const n = { quizGate: 60 } as Numbers;
	const plant = (rules: RuleIndex['rules'], files: Record<string, RuleFile>) => ({
		index: { version: 1, numbers: 'numbers.json', rules },
		files: { 'numbers.json': n, ...files }
	});
	const gate: RuleFile = {
		rule: 'quiz-gate',
		about: '',
		examples: [{ name: 'open', input: { correct: 3, total: 5 }, expect: { open: true } }]
	};
	const run = (p: ReturnType<typeof plant>) => runExamples(p.index, p.files, registry);

	it('runner: a rule file whose "rule" is not its index id fails', () => {
		const p = plant([{ id: 'quiz-gate', file: 'g.json', fr: [], apps: ['web'] }], { 'g.json': { ...gate, rule: 'stars' } });
		expect(run(p).join('\n')).toMatch(/quiz-gate.*stars/);
	});

	it('runner: a listed rule with no examples fails', () => {
		const p = plant([{ id: 'quiz-gate', file: 'g.json', fr: [], apps: ['web'] }], { 'g.json': { ...gate, examples: [] } });
		expect(run(p).join('\n')).toMatch(/quiz-gate.*no examples/);
	});

	it('runner: a rule listed for web with no function fails', () => {
		const p = plant([{ id: 'no-such-rule', file: 'g.json', fr: [], apps: ['web'] }], { 'g.json': { ...gate, rule: 'no-such-rule' } });
		expect(run(p).join('\n')).toMatch(/no-such-rule.*no function/);
	});

	it('runner: a run in which nothing ran fails', () => {
		expect(run(plant([], {})).join('\n')).toMatch(/nothing ran/);
	});

	it('runner: a rule whose apps leave web out is not run', () => {
		const p = plant(
			[
				{ id: 'quiz-gate', file: 'g.json', fr: [], apps: ['web', 'android'] },
				{ id: 'android-only', file: 'a.json', fr: [], apps: ['android'] }
			],
			{ 'g.json': gate, 'a.json': { ...gate, rule: 'android-only' } }
		);
		expect(run(p)).toEqual([]);
	});

	it('runner: a wrong answer is reported with its example name', () => {
		const p = plant([{ id: 'quiz-gate', file: 'g.json', fr: [], apps: ['web'] }], {
			'g.json': { ...gate, examples: [{ name: 'closed-by-mistake', input: { correct: 3, total: 5 }, expect: { open: false } }] }
		});
		expect(run(p).join('\n')).toMatch(/quiz-gate: closed-by-mistake/);
	});
});

// FR-133's name limit, the note limit, the exam's last minute (FR-98) and the proposed S4 sync/name limits are read from here (F-030, S4-08).
it('numbers.json limits: the name limit is 60, the note limit 500, the last minute 60, and the S4 limits match', () => {
	expect(numbers.limits).toEqual({
		nameChars: 60,
		noteChars: 500,
		lastMinuteSeconds: 60,
		syncItems: 100,
		syncBytes: 65536,
		progressRows: 500,
		personNameChars: 40
	});
});

it('FR-45 FR-54: numbers.signCheck keeps the load limit at 10 seconds, 90 for a first download, and the camera-off limit at 1000 milliseconds', () => {
	expect(numbers.signCheck.loadLimitSeconds).toBe(10);
	expect(numbers.signCheck.firstLoadLimitSeconds).toBe(90);
	expect(numbers.signCheck.cameraOffWithinMs).toBe(1000);
});

it("FR-51: numbers.signCheck's three hand numbers are fractions between 0 and 1", () => {
	expect(numbers.signCheck.tooDarkBelow).toBeGreaterThan(0);
	expect(numbers.signCheck.tooDarkBelow).toBeLessThan(1);
	expect(numbers.signCheck.edgeMargin).toBeGreaterThan(0);
	expect(numbers.signCheck.edgeMargin).toBeLessThan(1);
	expect(numbers.signCheck.tooFarBelow).toBeGreaterThan(0);
	expect(numbers.signCheck.tooFarBelow).toBeLessThan(1);
	expect(numbers.signCheck.tryWindowSeconds).toBeGreaterThanOrEqual(1);
});
