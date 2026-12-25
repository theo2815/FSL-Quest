// The Progress holder (S2-25; F-183; FR-56, FR-58, FR-65): the same numbers as the quest maps, worked out by core from
// the stored best rows, saved runs and badges, and the next step as Home offers it. The rules stay in core; this file
// only gathers the facts and turns IDs into words.
import { cameraSigns, type Content } from '#lib/core/content.ts';
import type { BadgeId, CardId, ChallengeId, FinalQuestId, LessonId, SignId } from '#lib/core/ids.ts';
import { nextStep, type NextStep } from '#lib/core/nextStep.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { courseStatus, percent, totals } from '#lib/core/progress.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { CARDS, cardStops } from '#lib/core/unlock.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import type { Store } from '#lib/data/store.ts';
import { lang, t } from '#lib/data/text.svelte.ts';
import type { BadgeId as ShownBadge, ProgressEvents, ProgressState } from './ProgressScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type ProgressDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	online: () => boolean;
	nav: {
		lesson(id: LessonId): void;
		challenge(id: ChallengeId): void;
		finalQuest(id: FinalQuestId): void;
		course(card: CardId): void;
		certificate(card?: CardId): void;
		tab(to: 'home' | 'practice' | 'settings'): void;
	};
};

/** The six badges in the order Progress shows them (FR-58). */
const BADGES: readonly ShownBadge[] = ['first', 'alpha', 'perfect', 'camera', 'health', 'quest'];

type Facts = { best: ReadonlyMap<string, Best>; runs: ReadonlySet<string>; camera: ReadonlySet<SignId>; badges: ReadonlySet<BadgeId> };

export function createProgressHolder(d: ProgressDeps): {
	readonly state: ProgressState | null;
	/** The stored rows could not be read: the page says so, never empty progress. */
	readonly failed: boolean;
	readonly events: ProgressEvents;
	load(): Promise<void>;
} {
	const c = d.content;
	let facts = $state.raw<Facts>();
	let failed = $state(false);
	const next = $derived(facts ? nextStep(facts.best, c, facts.camera, d.numbers, facts.runs) : null);
	// A stop's name as Home and the quest map give it (home.holder's stopName: a feature cannot import another feature).
	const name = (s: NextStep) => {
		if (s.kind === 'lesson') return c.lessons.get(s.id)?.name[lang()] ?? '';
		if (s.kind === 'final') return t('s10.final');
		return t('s10.challenge.of', { name: [...c.topics.values()].find((tp) => tp.challenge.id === s.id)?.name[lang()] ?? '' });
	};
	return {
		get failed() {
			return failed;
		},
		get state(): ProgressState | null {
			if (!facts) return null;
			const { best, runs, camera, badges } = facts;
			const sum = totals(best, c);
			return {
				offline: !d.online(),
				backup: 'on-phone',
				...(next ? { next: { id: next.id, name: name(next), started: next.started } } : {}),
				...(best.size === 0
					? {}
					: {
							done: {
								...sum,
								badges: { n: BADGES.filter((b) => badges.has(b)).length, total: BADGES.length },
								courses: CARDS.map((id) => {
									const status = courseStatus(id, best, c, camera, d.numbers, runs);
									// Progress draws no locked course: a course not open yet is not started (FR-65).
									return { id, percent: percent(id, best, c), status: status === 'completed' || status === 'in-progress' ? status : 'not-started' };
								}),
								badgeList: BADGES.map((id) => ({ id, earned: badges.has(id) }))
							}
						})
			};
		},
		events: {
			onOpenCourse: (id) => d.nav.course(id),
			onCertificate: (id) => d.nav.certificate(id),
			onNext: () => {
				if (next?.kind === 'lesson') d.nav.lesson(next.id);
				else if (next?.kind === 'challenge') d.nav.challenge(next.id);
				else if (next?.kind === 'final') d.nav.finalQuest(next.id);
			},
			onHome: () => d.nav.tab('home'),
			onPractice: () => d.nav.tab('practice'),
			onSettings: () => d.nav.tab('settings')
		},
		async load() {
			failed = false;
			try {
				await d.store.check();
				const ids = CARDS.flatMap((card) => cardStops(c, card).map((s) => s.id));
				const saved = await Promise.all(ids.map(async (id) => ((await d.store.run.get(id)) ? [id] : [])));
				facts = {
					best: await d.store.best.all(),
					// eslint-disable-next-line svelte/prefer-svelte-reactivity -- read whole by load and never changed in place
					runs: new Set(saved.flat()),
					camera: cameraSigns(c, buildKind()),
					// eslint-disable-next-line svelte/prefer-svelte-reactivity -- read whole by load and never changed in place
					badges: new Set((await d.store.badges.all()).map((b) => b.id))
				};
			} catch {
				facts = undefined;
				failed = true;
			}
		}
	};
}
