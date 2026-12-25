// The quest map holder (S2-21; F-010, F-021, F-067; FR-24, FR-25): one course's stops in order with their marks, what
// opens a locked one, and the next step in this course. The rules stay in core.
import type { Content } from '#lib/core/content.ts';
import type { CardId, LessonId } from '#lib/core/ids.ts';
import { nextStep, type NextStep } from '#lib/core/nextStep.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { stopStatus } from '#lib/core/progress.ts';
import { signCheckLater } from '#lib/core/signCheckLater.ts';
import { cardStops, cardUnlocked, type Stop } from '#lib/core/unlock.ts';
import { paused, setPaused } from '#lib/data/motion.svelte.ts';
import type { Store } from '#lib/data/store.ts';
import { t } from '#lib/data/text.svelte.ts';
import { loadFacts, nextWords, openStop, stopName, type Facts, type StopNav } from './home.holder.svelte.ts';
import { createOfflineHolder } from './offline.holder.svelte.ts';
import type { QuestMapEvents, QuestMapState } from './QuestMapScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type QuestMapDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	online: () => boolean;
	nav: StopNav & { home(replace?: boolean): void; tab(to: 'practice' | 'progress' | 'settings'): void; signCheck(id: LessonId): void };
};

export function createQuestMapHolder(
	d: QuestMapDeps,
	card: CardId
): {
	readonly state: QuestMapState | null;
	/** The stored rows could not be read: the page says so, never empty progress. */
	readonly failed: boolean;
	readonly events: QuestMapEvents;
	/** SCR-40 for a stop not yet on this device, tapped offline (S2-29b). */
	readonly offline: ReturnType<typeof createOfflineHolder>;
	load(): Promise<void>;
	start(): () => void;
} {
	const c = d.content;
	const offline = createOfflineHolder(d);
	// A stop not yet on this device opens SCR-40 instead of a page that cannot load offline.
	const go = (s: Stop | NextStep | null | undefined) => (s && offline.needsInternet(s.id) ? offline.openSheet() : openStop(d.nav, s));
	const stops = cardStops(c, card);
	let facts = $state.raw<Facts>();
	let failed = $state(false);
	const status = (id: string, f: Facts) => stopStatus(id, f.best, c, f.camera, d.numbers, f.runs);
	const next = $derived(facts ? nextStep(facts.best, c, facts.camera, d.numbers, facts.runs, [card]) : null);
	return {
		get failed() {
			return failed;
		},
		get state(): QuestMapState | null {
			if (!facts) return null;
			const f = facts;
			const words = nextWords(c, next);
			return {
				course: card,
				firstVisit: f.best.size === 0,
				offline: !d.online(),
				backup: 'on-phone',
				...(words ? { next: words } : {}),
				stops: stops.map((s, i) => {
					const st = status(s.id, f);
					// A Final Quest waits for every step above it; any other stop for the one before it.
					const opens = s.kind === 'final' ? t('s10.opens.all') : i > 0 ? t('s10.opens.after', { name: stopName(c, stops[i - 1]) }) : undefined;
					return {
						id: s.id,
						name: stopName(c, s),
						kind: s.kind,
						status: st,
						...(next?.id === s.id ? { next: true } : {}),
						...(st === 'locked' && opens ? { opens } : {}),
						...(offline.needsInternet(s.id) ? { needsInternet: true } : {}),
						...(s.kind === 'lesson' && signCheckLater({ best: f.best.get(s.id), cameraSigns: (c.lessons.get(s.id)?.signs ?? []).filter((x) => f.camera.has(x)).length })
							? { signCheck: true as const }
							: {})
					};
				}),
				paused: paused()
			};
		},
		events: {
			onBack: () => d.nav.home(),
			onNext: () => go(next),
			onOpenStop: (id) => {
				if (facts && status(id, facts) !== 'locked') go(stops.find((s) => s.id === id));
			},
			// A lesson not yet on this device opens SCR-40, as its stop does.
			onSignCheckLater: (id) => (offline.needsInternet(id) ? offline.openSheet() : d.nav.signCheck(id)),
			onTogglePause: () => setPaused(!paused()),
			onPractice: () => d.nav.tab('practice'),
			onProgress: () => d.nav.tab('progress'),
			onSettings: () => d.nav.tab('settings')
		},
		offline,
		start: () => offline.start(),
		async load() {
			failed = false;
			try {
				await d.store.check();
				const f = await loadFacts(d);
				// A card the content lacks, or one still locked, has no map to show: Home says what opens it.
				if (!cardUnlocked(card, f.best, c, d.numbers)) d.nav.home(true);
				else facts = f;
			} catch {
				facts = undefined;
				failed = true;
			}
		}
	};
}
