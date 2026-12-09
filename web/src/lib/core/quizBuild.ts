import type { Rng } from '#lib/core/clock.ts';
import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';

/** One question. For a Match board, options are its pair signs and sign is the first of them. */
export type QuizItem = { id: string; kind: 'watch-pick' | 'match'; sign: SignId; options: SignId[] };
export type QuizInput = {
	activity: 'quick' | 'challenge' | 'final';
	lesson: readonly SignId[];
	topic: readonly SignId[];
	card: readonly SignId[];
	cameraCount?: number;
};

const clamp = (x: number, r: { min: number; max: number }) => Math.min(r.max, Math.max(r.min, x));

/**
 * FR-28, FR-34, FR-128: the questions of a Quick Quiz, a Challenge or a Final Quest, as shared/rules/quiz-build.json
 * says. A short list is asked round again; a Match board is one question.
 */
export function buildQuiz(i: QuizInput, n: Numbers, rng: Rng): QuizItem[] {
	const asked = i.activity === 'quick' ? i.lesson : i.activity === 'challenge' ? i.topic : i.card;
	const count =
		i.activity === 'quick'
			? n.quizSize.quick
			: i.activity === 'challenge'
				? clamp(i.topic.length, n.quizSize.challenge)
				: (i.cameraCount ?? 0) > 0
					? Math.max(0, n.quizSize.finalQuest.max - i.cameraCount!)
					: clamp(i.card.length, n.quizSize.finalQuest);
	// k signs from the lists in order, never `not` or one already picked.
	const pick = (k: number, lists: readonly (readonly SignId[])[], not: SignId) => {
		const picked: SignId[] = [];
		for (const list of lists) {
			let left = list.filter((s) => s !== not && !picked.includes(s));
			while (picked.length < k && left.length > 0) {
				const s = left[rng.int(left.length)];
				picked.push(s);
				left = left.filter((x) => x !== s);
			}
		}
		return picked;
	};
	const deck: SignId[] = [];
	const items: QuizItem[] = [];
	for (let q = 0; q < count; q++) {
		if (deck.length === 0) {
			deck.push(...asked);
			for (let j = deck.length - 1; j >= 1; j--) {
				const r = rng.int(j + 1);
				[deck[j], deck[r]] = [deck[r], deck[j]];
			}
		}
		const sign = deck.shift()!;
		const id = `q${q + 1}`;
		if ((q + 1) % n.quizBuild.matchOneIn === 0) {
			items.push({ id, kind: 'match', sign, options: [sign, ...pick(n.quizBuild.matchPairs - 1, [asked, i.topic, i.card], sign)] });
		} else {
			const options = pick(n.quizBuild.watchPickOptions - 1, [i.topic, i.card], sign);
			options.splice(rng.int(options.length + 1), 0, sign);
			items.push({ id, kind: 'watch-pick', sign, options });
		}
	}
	return items;
}
