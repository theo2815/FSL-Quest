// The practice sets (F-183, F-023; FR-66, FR-67, FR-68, FR-69). Examples: shared/rules/practice-sets.json. Practice
// never changes a best row: these only pick signs and list lessons.
import type { Rng } from './clock.ts';
import type { Content } from './content.ts';
import type { LessonId, SignId } from './ids.ts';
import { mistakeSet, type SignNote } from './notes.ts';
import type { Numbers } from './numbers.ts';
import type { Best } from './rules/merge.ts';
import { CARDS, cardStops, stopUnlocked } from './unlock.ts';

export type PracticeKind = 'mistakes' | 'shuffle' | 'lesson';

/** What the practice sets read from the content: every lesson in card order with its signs, and the unlocked ones. */
export function practiceInput(c: Content, best: ReadonlyMap<string, Best>, n: Numbers): { lessons: Map<LessonId, readonly SignId[]>; unlocked: LessonId[] } {
	const ids = CARDS.flatMap((card) => cardStops(c, card)).flatMap((s) => (s.kind === 'lesson' ? [s.id] : []));
	return { lessons: new Map(ids.map((id) => [id, c.lessons.get(id)?.signs ?? []])), unlocked: ids.filter((id) => stopUnlocked(id, best, c, n)) };
}

/** mistakes: the missed signs (FR-67); shuffle: setSize signs of the unlocked lessons (FR-68); lesson: an unlocked
 * lesson's signs in order, none for a locked one (FR-66). */
export function practiceSigns(a: {
	kind: PracticeKind;
	lesson?: LessonId;
	lessons: ReadonlyMap<LessonId, readonly SignId[]>;
	unlocked: readonly LessonId[];
	notes: readonly SignNote[];
	n: Numbers;
	rng: Rng;
}): SignId[] {
	if (a.kind === 'mistakes') return mistakeSet(a.notes, a.n);
	if (a.kind === 'lesson') return a.lesson !== undefined && a.unlocked.includes(a.lesson) ? [...(a.lessons.get(a.lesson) ?? [])] : [];
	const pool = [...new Set([...a.lessons].filter(([id]) => a.unlocked.includes(id)).flatMap(([, signs]) => signs))];
	const set: SignId[] = [];
	while (set.length < a.n.practice.setSize && pool.length > 0) set.push(...pool.splice(a.rng.int(pool.length), 1));
	return set;
}

/** Every unlocked lesson, in lessons order, played or not, with the stars of its best row (null with none). */
export function practiceLessons(a: {
	lessons: ReadonlyMap<LessonId, readonly SignId[]>;
	unlocked: readonly LessonId[];
	best: ReadonlyMap<string, Best>;
}): { id: LessonId; stars: 1 | 2 | 3 | null }[] {
	return [...a.lessons.keys()]
		.filter((id) => a.unlocked.includes(id))
		.map((id) => {
			const stars = a.best.get(id)?.stars;
			return { id, stars: stars === 1 || stars === 2 || stars === 3 ? stars : null };
		});
}
