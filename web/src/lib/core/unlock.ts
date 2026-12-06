// What is open (F-183; FR-23, FR-25, FR-36, FR-48). Examples: shared/rules/unlock.json.
import type { Content } from './content.ts';
import type { CardId } from './ids.ts';
import type { Numbers } from './numbers.ts';
import type { Best } from './rules/merge.ts';

export type StopKind = 'lesson' | 'challenge' | 'final';
export type Stop = { id: string; kind: StopKind };

/** The four course cards in the order Home shows them (FR-22). */
export const CARDS: readonly CardId[] = ['alphabet', 'everyday', 'school', 'health'];

/** A card's stops in order: each topic's lessons then its Challenge, and last the Final Quest. */
export function cardStops(c: Content, card: CardId): Stop[] {
	const k = c.cards.get(card);
	if (!k) return [];
	const topics = k.topics.flatMap((id) => c.topics.get(id) ?? []);
	return [
		...topics.flatMap((tp): Stop[] => [...tp.lessons.map((id) => ({ id, kind: 'lesson' as const })), { id: tp.challenge.id, kind: 'challenge' }]),
		{ id: k.finalQuest.id, kind: 'final' }
	];
}

/** The card a stop is on, or undefined for an ID the content does not have. */
export const cardOf = (c: Content, stopId: string): CardId | undefined => CARDS.find((card) => cardStops(c, card).some((s) => s.id === stopId));

const done = (best: ReadonlyMap<string, Best>) => (s: Stop) => best.get(s.id)?.completed === true;

/** The first stop is open; another is open when the one before it is completed; a Final Quest when all before it are. */
export function unlockedStep(steps: readonly Stop[], best: ReadonlyMap<string, Best>, ask: string): boolean {
	const i = steps.findIndex((s) => s.id === ask);
	if (i <= 0) return i === 0;
	return steps[i].kind === 'final' ? steps.slice(0, i).every(done(best)) : done(best)(steps[i - 1]);
}

/** Alphabet is always open; another card when every Alphabet lesson has the stars numbers.json asks (no row is 0). */
export function unlockedCard(alphabetLessons: readonly string[], best: ReadonlyMap<string, Best>, ask: CardId, n: Numbers): boolean {
	return ask === 'alphabet' || alphabetLessons.every((id) => (best.get(id)?.stars ?? 0) >= n.unlock.starsToOpenOtherCards);
}

export function cardUnlocked(card: CardId, best: ReadonlyMap<string, Best>, c: Content, n: Numbers): boolean {
	const alphabet = cardStops(c, 'alphabet').filter((s) => s.kind === 'lesson').map((s) => s.id);
	return c.cards.has(card) && unlockedCard(alphabet, best, card, n);
}

/** A stop is open when its card is open and the step rule opens it; an unknown ID is never open. */
export function stopUnlocked(stopId: string, best: ReadonlyMap<string, Best>, c: Content, n: Numbers): boolean {
	const card = cardOf(c, stopId);
	return card !== undefined && cardUnlocked(card, best, c, n) && unlockedStep(cardStops(c, card), best, stopId);
}
