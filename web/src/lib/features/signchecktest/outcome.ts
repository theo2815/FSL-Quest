// What one finished try of the Sign Check test page means to the tester (sign-check-test-friendly).
import type { TryAnswer } from '#lib/signcheck/index.ts';
import type { Why } from './counts.ts';

/** refused and accepted are of a try that was wrong on purpose. unseen: such a try in which the camera saw no usable
 *  hand, so it tested nothing; refused would praise the check for it. */
export type Outcome = 'matched' | 'missed' | 'refused' | 'accepted' | 'unseen';

export function outcomeOf(wrong: boolean, answer: TryAnswer): Outcome {
	if (answer.kind === 'matched') return wrong ? 'accepted' : 'matched';
	if (!wrong) return 'missed';
	return answer.kind === 'cant-see' ? 'unseen' : 'refused';
}

/** The reason under the message, only where it helps. The judge answers `distance` when nothing else fits (judge.ts), so
 *  after a wrong sign it misleads: this page leaves it out. A refused wrong sign needs no advice. */
export const reasonShown = (outcome: Outcome, why: Why | null): Why | null => (outcome === 'refused' || why === 'distance' ? null : why);
