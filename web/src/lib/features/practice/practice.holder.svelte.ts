// The Practice holder (S2-25; F-023, F-183; FR-66, FR-67, FR-68): the open lessons to replay, played or not, and how
// many signs wait in "Review my mistakes". The rules stay in core; this file only gathers the facts and turns IDs into
// words. A set itself is played by the practice run holder, at its own address.
import type { Content } from '#lib/core/content.ts';
import type { LessonId } from '#lib/core/ids.ts';
import { mistakeSet, type SignNote } from '#lib/core/notes.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { practiceInput, practiceLessons, type PracticeKind } from '#lib/core/practice.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import type { Store } from '#lib/data/store.ts';
import { lang } from '#lib/data/text.svelte.ts';
import type { PracticeEvents, PracticeState } from './PracticeScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type PracticeDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	online: () => boolean;
	nav: { practiceRun(kind: PracticeKind, lessonId?: LessonId): void; tab(to: 'home' | 'progress' | 'settings'): void };
};

export function createPracticeHolder(d: PracticeDeps): { readonly state: PracticeState | null; readonly events: PracticeEvents; load(): Promise<void> } {
	const c = d.content;
	let facts = $state.raw<{ best: ReadonlyMap<string, Best>; notes: SignNote[] }>();
	return {
		get state(): PracticeState | null {
			if (!facts) return null;
			const { lessons, unlocked } = practiceInput(c, facts.best, d.numbers);
			return {
				offline: !d.online(),
				backup: 'on-phone',
				// A stored note is outside input: one whose sign is in no lesson takes no place in the mistakes.
				mistakes: mistakeSet(facts.notes.filter((x) => [...lessons.values()].some((signs) => signs.includes(x.sign))), d.numbers).length,
				lessons: practiceLessons({ lessons, unlocked, best: facts.best }).map((l) => ({
					id: l.id,
					name: c.lessons.get(l.id)?.name[lang()] ?? '',
					...(l.stars ? { stars: l.stars } : {})
				})),
				someLocked: unlocked.length < lessons.size
			};
		},
		events: {
			onReview: () => d.nav.practiceRun('mistakes'),
			onShuffle: () => d.nav.practiceRun('shuffle'),
			onReplay: (id) => d.nav.practiceRun('lesson', id),
			onHome: () => d.nav.tab('home'),
			onProgress: () => d.nav.tab('progress'),
			onSettings: () => d.nav.tab('settings')
		},
		async load() {
			facts = { best: await d.store.best.all(), notes: await d.store.notes.all() };
		}
	};
}
