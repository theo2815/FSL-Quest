import { describe, expect, it } from 'vitest';
import type { TryRow } from '#lib/data/accuracy.ts';
import { tallyLines } from './tally.ts';

const row = (sign: string, intent: 'correct' | 'wrong', matched = 0, notMatched = 0, cantSee = 0): TryRow => ({
	key: `${sign}|${intent}`,
	sign,
	intent,
	matched,
	notMatched,
	cantSee
});
const zero = { matched: 0, notMatched: 0, cantSee: 0 };

describe('tally', () => {
	it('tally: lines are sorted by sign with correct before wrong', () => {
		const lines = tallyLines([row('c', 'wrong', 1), row('a', 'wrong', 0, 2), row('c', 'correct', 3), row('a', 'correct', 4)]);
		expect(lines).toEqual([
			{ sign: 'a', correct: { matched: 4, notMatched: 0, cantSee: 0 }, wrong: { matched: 0, notMatched: 2, cantSee: 0 } },
			{ sign: 'c', correct: { matched: 3, notMatched: 0, cantSee: 0 }, wrong: { matched: 1, notMatched: 0, cantSee: 0 } }
		]);
	});

	it('tally: a sign with only wrong tries still gets a line with zero correct counts', () => {
		expect(tallyLines([row('q', 'wrong', 2, 1)])).toEqual([{ sign: 'q', correct: zero, wrong: { matched: 2, notMatched: 1, cantSee: 0 } }]);
	});

	it('tally: totals add matched, notMatched and cantSee per intent', () => {
		const [line] = tallyLines([row('m', 'correct', 5, 2, 1), row('m', 'wrong', 1, 4, 3)]);
		expect(line.correct).toEqual({ matched: 5, notMatched: 2, cantSee: 1 });
		expect(line.wrong).toEqual({ matched: 1, notMatched: 4, cantSee: 3 });
	});
});
