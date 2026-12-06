import type { Activity } from './engine/plan.ts';
import type { Numbers } from './numbers.ts';

export type TriesAction = 'try-again' | 'replay-demo-then-3-more' | 'only-skip' | 'not-passed-next-item';

/** FR-44, FR-51: what follows a camera try that did not pass. A try the camera could not see is not a miss (canSee false).
 * Skip for now stays on every camera step. Examples: shared/rules/tries.json. */
export function triesAction(i: { activity: Activity; misses: number; canSee: boolean }, n: Numbers): TriesAction {
	const count = i.misses + (i.canSee ? 1 : 0);
	if (i.activity === 'final') return count >= n.tries.base ? 'not-passed-next-item' : 'try-again';
	if (count >= n.tries.base + n.tries.more) return 'only-skip';
	return count === n.tries.base && n.tries.demoReplay ? 'replay-demo-then-3-more' : 'try-again';
}
