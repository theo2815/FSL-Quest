// The badges earned (F-022, F-183; FR-58). Worked out from the stored rows; an earned one is written once by the holder.
// Examples: shared/rules/badges.json.
import type { BadgeId, CardId } from './ids.ts';
import type { SignNote } from './notes.ts';
import type { Numbers } from './numbers.ts';
import { lessonStatus } from './rules/lessonStatus.ts';
import type { Best } from './rules/merge.ts';
import { CARDS, type StopKind } from './unlock.ts';

/** What the stored best row never holds: the stop's kind, and how many of its signs are on the camera list. */
export type StopInfo = { kind: StopKind; cameraSigns: number };

/** Every badge earned, each once, in the order first, alpha, perfect, camera, health, quest: two may come at once. */
export function earnedBadges(
	i: { best: ReadonlyMap<string, Best>; info: ReadonlyMap<string, StopInfo>; notes: readonly SignNote[]; finalsPassed: readonly CardId[] },
	n: Numbers
): BadgeId[] {
	const rows = [...i.best].map(([id, b]) => ({ b, info: i.info.get(id) }));
	const firstTry = new Set(i.notes.filter((x) => x.firstTryPass).map((x) => x.sign));
	const finals = new Set(i.finalsPassed);
	const perfect = rows.some(
		({ b, info }) =>
			info?.kind === 'lesson' &&
			b.stars === 3 &&
			lessonStatus({ locked: false, started: true, quizPassed: b.quizPassed, signCheckPassed: b.signCheckPassed, completed: b.completed, cameraSigns: info.cameraSigns }) === 'mastered'
	);
	const earned: [BadgeId, boolean][] = [
		['first', rows.some(({ b }) => b.signCheckPassed) || firstTry.size > 0],
		['alpha', finals.has('alphabet')],
		['perfect', perfect],
		['camera', firstTry.size >= n.badges.cameraProSigns],
		['health', finals.has('health')],
		['quest', CARDS.every((c) => finals.has(c))]
	];
	return earned.filter(([, yes]) => yes).map(([id]) => id);
}
