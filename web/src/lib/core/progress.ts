// A stop's and a course's status, and how much of a course is done (F-183; FR-24, FR-32, FR-48, FR-65). Worked out from
// the stored best rows and saved runs, never stored. Examples: shared/rules/percent.json, course-status.json.
import type { Content } from './content.ts';
import type { CardId, SignId } from './ids.ts';
import type { Numbers } from './numbers.ts';
import { lessonStatus, type Status } from './rules/lessonStatus.ts';
import type { Best } from './rules/merge.ts';
import { cardStops, cardUnlocked, stopUnlocked } from './unlock.ts';

const isDone = (s: Status) => s === 'completed' || s === 'mastered';

/** Steps completed or mastered over all steps, in whole percent rounded down; 0 for no steps. */
export const percentOf = (steps: readonly Status[]): number => (steps.length ? Math.floor((steps.filter(isDone).length * 100) / steps.length) : 0);

/** locked when not open; completed when its Final Quest is passed; in progress once a step moved or has a saved run. */
export function courseStatusOf(i: { open: boolean; steps: readonly { status: Status; started: boolean }[]; finalPassed: boolean }): Status {
	if (!i.open) return 'locked';
	if (i.finalPassed) return 'completed';
	return i.steps.some((s) => s.started || (s.status !== 'locked' && s.status !== 'not-started')) ? 'in-progress' : 'not-started';
}

/** `runs` holds the stop IDs that have a saved run; a stop is started when it has a best row or a saved run. */
export function stopStatus(
	stopId: string,
	best: ReadonlyMap<string, Best>,
	c: Content,
	camera: ReadonlySet<SignId>,
	n: Numbers,
	runs: ReadonlySet<string>
): Status {
	const locked = !stopUnlocked(stopId, best, c, n);
	const b = best.get(stopId);
	const started = b !== undefined || runs.has(stopId);
	const lesson = c.lessons.get(stopId);
	if (lesson)
		return lessonStatus({
			locked,
			started,
			quizPassed: b?.quizPassed ?? false,
			signCheckPassed: b?.signCheckPassed ?? false,
			completed: b?.completed ?? false,
			cameraSigns: lesson.signs.filter((s) => camera.has(s)).length
		});
	// shortcut: a Challenge or Final Quest is only locked, completed or started here; S2-23 swaps in challengeStatus
	if (locked) return 'locked';
	if (b?.completed) return 'completed';
	return started ? 'in-progress' : 'not-started';
}

/** Stops completed over all stops of the card: lessons, Challenges and the Final Quest, each once (FR-65). */
export function percent(card: CardId, best: ReadonlyMap<string, Best>, c: Content): number {
	return percentOf(cardStops(c, card).map((s) => (best.get(s.id)?.completed ? 'completed' : 'not-started')));
}

/** "Completed" on a course means its Final Quest is passed (F-183). */
export function courseStatus(
	card: CardId,
	best: ReadonlyMap<string, Best>,
	c: Content,
	camera: ReadonlySet<SignId>,
	n: Numbers,
	runs: ReadonlySet<string>
): Status {
	const stops = cardStops(c, card);
	const final = c.cards.get(card)?.finalQuest.id;
	return courseStatusOf({
		open: cardUnlocked(card, best, c, n),
		steps: stops.map((s) => ({ status: stopStatus(s.id, best, c, camera, n, runs), started: best.has(s.id) || runs.has(s.id) })),
		// shortcut: a passed Final Quest is its best row's completed, as unlock, percent and nextStep read it; S2-23's
		// finalQuestPassed decides it for all four
		finalPassed: final !== undefined && best.get(final)?.completed === true
	});
}
