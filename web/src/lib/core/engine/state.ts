import type { Plan } from '#lib/core/engine/plan.ts';
import type { SignId } from '#lib/core/ids.ts';

/** What a run added, kept from its first quiz result on so a run closed before the best merge can rebuild its summary (F-188). */
export type RunOutcome = { stars: 0 | 1 | 2 | 3; pointsAdded: number; again: boolean; passed: boolean };
/** sign: which sign of a camera item this right answer passed (S3 audit answer 2). notPassed: a Final Quest camera item that used all its tries (FR-44); it is not a skip. */
export type Answer = { step: number; right: boolean; sign?: SignId; skipped?: true; notPassed?: true };
/** One run, saved after every step (NFR-40). matched: right pairs so far on the Match board on screen. result: the quiz result. */
export type RunState = {
	v: 1;
	index: number;
	phase: 'learn' | 'quiz' | 'result' | 'camera' | 'done';
	answers: readonly Answer[];
	tries: number;
	matched: number;
	savedAt: string;
	result?: RunOutcome;
};
/** What the device keeps of a run: the plan as built, so a resume shows the same questions, and the run state. */
export type SavedRun = { plan: Plan; state: RunState };
