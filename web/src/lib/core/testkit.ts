// Tests only: never imported by app code. Runs the shared rule examples (shared/rules/index.json, NFR-52).
import { isDeepStrictEqual } from 'node:util';
import type { Rng } from './clock.ts';
import type { Numbers } from './numbers.ts';
import { lessonStatus } from './rules/lessonStatus.ts';
import { mergeBest, type Best } from './rules/merge.ts';
import { pointsFor } from './rules/points.ts';
import { gateOpen } from './rules/quizGate.ts';
import { starsFor } from './rules/stars.ts';

export type RuleIndex = {
	version: number;
	numbers: string;
	rules: readonly { id: string; file: string; fr: readonly string[]; apps: readonly string[] }[];
};
export type RuleFile = { rule: string; about: string; examples: readonly { name: string; input: unknown; expect: unknown }[] };
// eslint-disable-next-line @typescript-eslint/no-explicit-any -- each rule reads the input shape of its own example file
export type Registry = Record<string, (input: any, n: Numbers) => unknown>;

type Quiz = { correct: number; total: number };

/** Each rule id of index.json that the website runs, wrapped to give the shape of its examples' expect. */
export const registry: Registry = {
	stars: (i: Quiz, n) => ({ stars: starsFor(i.correct, i.total, n) }),
	'quiz-gate': (i: Quiz, n) => ({ open: gateOpen(i.correct, i.total, n) }),
	'lesson-status': (i: Parameters<typeof lessonStatus>[0]) => ({ status: lessonStatus(i) }),
	points: (i: Parameters<typeof pointsFor>[0], n) => ({ points: pointsFor(i, n) }),
	'best-merge': (i: { a: Best; b: Best }) => ({ best: mergeBest(i.a, i.b) })
};

/** Gives the listed whole numbers in order, and throws when it runs out. */
export function replayRng(randoms: readonly number[]): Rng {
	let next = 0;
	return {
		int() {
			if (next >= randoms.length) throw new Error(`replayRng ran out after ${randoms.length} numbers`);
			return randoms[next++];
		}
	};
}

/** Runs every example of every rule listed for web. Gives the problems found; empty means pass. */
export function runExamples(index: RuleIndex, files: Readonly<Record<string, unknown>>, rules: Registry): string[] {
	const n = files[index.numbers] as Numbers;
	const problems: string[] = [];
	let ran = 0;
	for (const r of index.rules.filter((r) => r.apps.includes('web'))) {
		const file = files[r.file] as RuleFile;
		const fn = rules[r.id];
		if (file.rule !== r.id) problems.push(`${r.id}: ${r.file} says its rule is ${file.rule}`);
		else if (file.examples.length === 0) problems.push(`${r.id}: no examples`);
		else if (!fn) problems.push(`${r.id}: listed for web but has no function`);
		else
			for (const e of file.examples) {
				const got = fn(e.input, n);
				ran++;
				if (!isDeepStrictEqual(got, e.expect)) problems.push(`${r.id}: ${e.name}: gave ${JSON.stringify(got)}, expected ${JSON.stringify(e.expect)}`);
			}
	}
	if (ran === 0) problems.push('nothing ran');
	return problems;
}
