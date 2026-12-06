// The next step to offer (F-067, F-183; FR-24). Examples: shared/rules/next-step.json.
import type { Content } from './content.ts';
import type { CardId, SignId } from './ids.ts';
import type { Numbers } from './numbers.ts';
import { stopStatus } from './progress.ts';
import type { Status } from './rules/lessonStatus.ts';
import type { Best } from './rules/merge.ts';
import { CARDS, cardStops, type StopKind } from './unlock.ts';

export type NextStep = { id: string; card: CardId; kind: StopKind; started: boolean };

/** The first step that is open and not done, with its saved-run fact; null when there is none. */
export function nextStepOf(steps: readonly { id: string; status: Status; started: boolean }[]): { id: string; started: boolean } | null {
	const s = steps.find((x) => x.status !== 'locked' && x.status !== 'completed' && x.status !== 'mastered');
	return s ? { id: s.id, started: s.started } : null;
}

/** The first open stop not completed, in card order with Alphabet first; null when every Final Quest is passed.
 *  `cards` narrows the search, as a quest map does for its own card. */
export function nextStep(
	best: ReadonlyMap<string, Best>,
	c: Content,
	camera: ReadonlySet<SignId>,
	n: Numbers,
	runs: ReadonlySet<string>,
	cards: readonly CardId[] = CARDS
): NextStep | null {
	const stops = cards.flatMap((card) => cardStops(c, card).map((s) => ({ ...s, card })));
	const next = nextStepOf(stops.map((s) => ({ id: s.id, status: stopStatus(s.id, best, c, camera, n, runs), started: runs.has(s.id) })));
	const stop = next && stops.find((s) => s.id === next.id);
	return stop ? { id: stop.id, card: stop.card, kind: stop.kind, started: next.started } : null;
}
