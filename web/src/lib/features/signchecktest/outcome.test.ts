import { describe, expect, it } from 'vitest';
import type { TryAnswer } from '#lib/signcheck/index.ts';
import { noCameraYet, type Why } from './counts.ts';
import { outcomeOf, reasonShown, type Outcome } from './outcome.ts';

const MISS: TryAnswer = { kind: 'not-matched', hint: 'distance' };
const NO_HAND: TryAnswer = { kind: 'cant-see', reason: 'no-hand' };

describe('sign-check-test-friendly outcome', () => {
	it.each<[wrong: boolean, answer: TryAnswer, Outcome]>([
		[false, { kind: 'matched' }, 'matched'],
		[false, MISS, 'missed'],
		[false, NO_HAND, 'missed'],
		[true, MISS, 'refused'],
		[true, { kind: 'matched' }, 'accepted'],
		// A wrong sign the camera never saw was not refused: that try tested nothing.
		[true, NO_HAND, 'unseen']
	])('sign-check-test-friendly: wrong on purpose %s with %o is %s', (wrong, answer, want) => {
		expect(outcomeOf(wrong, answer)).toBe(want);
	});

	it.each<[Outcome, Why | null, Why | null]>([
		['missed', 'slower', 'slower'],
		['missed', 'light', 'light'],
		['missed', 'no-hand', 'no-hand'],
		// The judge says closer or farther when nothing else fits, so it says nothing about the distance.
		['missed', 'distance', null],
		['unseen', 'too-far', 'too-far'],
		['refused', 'slower', null],
		['refused', 'light', null],
		['refused', 'distance', null],
		['matched', null, null],
		['accepted', null, null]
	])('sign-check-test-friendly: %s because of %s shows the reason %s', (outcome, why, want) => {
		expect(reasonShown(outcome, why)).toBe(want);
	});

	it('sign-check-test-friendly: the letters with no camera check are the ones the camera list lacks, and none when it has all', () => {
		const letters = ['sign-e', 'sign-a', 'sign-b', 'sign-t'];
		expect(noCameraYet(letters, ['sign-a', 'sign-b'])).toBe('E, T');
		expect(noCameraYet(letters, letters)).toBe('');
	});
});
