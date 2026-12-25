// The Home holder (S2-21; F-010, F-067, F-069, F-183; FR-22, FR-23, FR-24): the four courses and the next step, worked
// out by core from the stored best rows and saved runs. The rules stay in core; this file only gathers the facts and
// turns IDs into words.
import { cameraSigns, type Content } from '#lib/core/content.ts';
import type { CardId, ChallengeId, FinalQuestId, LessonId, SignId } from '#lib/core/ids.ts';
import { nextStep, type NextStep } from '#lib/core/nextStep.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { courseStatus } from '#lib/core/progress.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { CARDS, cardStops, type Stop } from '#lib/core/unlock.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import type { Store } from '#lib/data/store.ts';
import { lang, t } from '#lib/data/text.svelte.ts';
import type { HomeEvents, HomeState, Next } from './HomeScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type HomeDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	online: () => boolean;
	nav: StopNav & { course(card: CardId): void; tab(to: 'practice' | 'progress' | 'settings'): void };
};

/** The stored facts Home and a quest map read: the best rows, the stops with a saved run, the build's camera list. */
export type Facts = { best: ReadonlyMap<string, Best>; runs: ReadonlySet<string>; camera: ReadonlySet<SignId> };

export async function loadFacts(d: { content: Content; store: Store }): Promise<Facts> {
	const ids = CARDS.flatMap((card) => cardStops(d.content, card).map((s) => s.id));
	const saved = await Promise.all(ids.map(async (id) => ((await d.store.run.get(id)) ? [id] : [])));
	// eslint-disable-next-line svelte/prefer-svelte-reactivity -- read whole by load and never changed in place
	return { best: await d.store.best.all(), runs: new Set(saved.flat()), camera: cameraSigns(d.content, buildKind()) };
}

/** A stop's name in the text language: a lesson's own, a Challenge by its topic, the Final Quest. */
export function stopName(c: Content, s: Stop): string {
	if (s.kind === 'lesson') return c.lessons.get(s.id)?.name[lang()] ?? '';
	if (s.kind === 'final') return t('s10.final');
	const topic = [...c.topics.values()].find((tp) => tp.challenge.id === s.id);
	return t('s10.challenge.of', { name: topic?.name[lang()] ?? '' });
}

export const nextWords = (c: Content, n: NextStep | null): Next | undefined =>
	n ? { id: n.id, name: stopName(c, n), started: n.started } : undefined;

/** The addresses of the three kinds of stop. */
export type StopNav = { lesson(id: LessonId): void; challenge(id: ChallengeId): void; finalQuest(id: FinalQuestId): void };

/** Opens a stop by its kind. */
export function openStop(nav: StopNav, s: Stop | NextStep | null | undefined): void {
	if (s?.kind === 'lesson') nav.lesson(s.id);
	else if (s?.kind === 'challenge') nav.challenge(s.id);
	else if (s?.kind === 'final') nav.finalQuest(s.id);
}

export function createHomeHolder(d: HomeDeps): {
	readonly state: HomeState | null;
	/** The stored rows could not be read: the page says so, never empty progress. */
	readonly failed: boolean;
	readonly events: HomeEvents;
	load(): Promise<void>;
} {
	let facts = $state.raw<Facts>();
	let failed = $state(false);
	const next = $derived(facts ? nextStep(facts.best, d.content, facts.camera, d.numbers, facts.runs) : null);
	return {
		get failed() {
			return failed;
		},
		get state(): HomeState | null {
			if (!facts) return null;
			const { best, runs, camera } = facts;
			const words = nextWords(d.content, next);
			return {
				firstVisit: best.size === 0,
				offline: !d.online(),
				backup: 'on-phone',
				...(words ? { next: words } : {}),
				courses: CARDS.map((id) => ({
					id,
					status: courseStatus(id, best, d.content, camera, d.numbers, runs),
					...(next?.card === id ? { current: true } : {})
				}))
			};
		},
		events: {
			onNext: () => openStop(d.nav, next),
			onOpenCourse: (id) => d.nav.course(id),
			onPractice: () => d.nav.tab('practice'),
			onProgress: () => d.nav.tab('progress'),
			onSettings: () => d.nav.tab('settings')
		},
		async load() {
			failed = false;
			try {
				await d.store.check();
				facts = await loadFacts(d);
			} catch {
				facts = undefined;
				failed = true;
			}
		}
	};
}
