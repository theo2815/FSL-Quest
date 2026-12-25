// What the pages' state holders are handed (S2-10, F-010). Built once, so every page shares one store. The clock and
// random numbers live here, outside core.
import { goto } from '$app/navigation';
import { resolve } from '$app/paths';
import type { Clock, Rng } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import type { CardId, ChallengeId, FinalQuestId, LessonId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import type { PracticeKind } from '#lib/core/practice.ts';
import { buildKind, previewLine } from '#lib/data/buildKind.ts';
import { loadContent } from '#lib/data/content.ts';
import { online } from '#lib/data/online.svelte.ts';
import { numbers } from '#lib/data/rules.ts';
import { store, type Store } from '#lib/data/store.ts';
import { createWebChecker, type SignCheckerFactory } from '#lib/signcheck/index.ts';
import { standInFromStorage } from '#lib/signcheck/standin.ts';

declare const __FSLQ_TESTLOGIN__: boolean;
declare const __FSLQ_CHECKER__: 'real' | 'standin';
if (__FSLQ_TESTLOGIN__ && typeof window !== 'undefined') void import('#lib/remote/testlogin.ts').then((m) => m.install(window));

export type Nav = {
	home(replace?: boolean): void;
	/** A main tab: it replaces the page in the history, so taps between tabs never pile up (F-186). */
	tab(to: 'home' | 'practice' | 'progress' | 'settings'): void;
	course(card: CardId): void;
	lesson(id: LessonId): void;
	/** Sign Check later: the camera-only run of a lesson (FR-134). */
	signCheck(id: LessonId): void;
	challenge(id: ChallengeId): void;
	finalQuest(id: FinalQuestId): void;
	/** The certificate of a course whose Final Quest is passed; left out, the one passed most recently. */
	certificate(card?: CardId): void;
	language(): void;
	welcome(): void;
	privacy(): void;
	settings(): void;
	/** Practice; replace: a refused or finished set leaves no history entry to come Back to. */
	practice(replace?: boolean): void;
	progress(): void;
	/** A practice set: Review my mistakes, a shuffle, or the replay of one lesson. */
	practiceRun(kind: PracticeKind, lessonId?: LessonId): void;
};
export type Deps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	nav: Nav;
	checker: SignCheckerFactory;
};

// The speed of a camera step, for the owner's phone check (OS-5): two numbers, printed and never stored or sent.
const printStats = (readyMs: number, fps: number) => console.info(`FSLQ-STATS ready_ms=${readyMs} fps=${fps.toFixed(1)}`);

let deps: Deps | undefined;

export function getDeps(): Deps {
	return (deps ??= {
		content: loadContent(buildKind()),
		numbers,
		store,
		clock: () => new Date().toISOString(),
		rng: { int: (max) => Math.floor(Math.random() * max) },
		online,
		nav: {
			// replace: Back from Home never returns to a finished lesson.
			home: (replace = false) => void goto(resolve('/home'), { replaceState: replace }),
			tab: (to) => void goto(resolve(`/${to}`), { replaceState: true }),
			course: (card) => void goto(resolve('/course/[card]', { card })),
			lesson: (id) => void goto(resolve('/lesson/[id]', { id })),
			signCheck: (id) => void goto(resolve('/lesson/[id]/sign-check', { id })),
			challenge: (id) => void goto(resolve('/challenge/[id]', { id })),
			finalQuest: (id) => void goto(resolve('/final-quest/[id]', { id })),
			// eslint-disable-next-line svelte/no-navigation-without-resolve -- a resolved path with its query added
			certificate: (card) => void goto(`${resolve('/certificate')}${card ? `?card=${card}` : ''}`),
			// Only the start page sends here, on a first open: Back then leaves the site instead of returning to it (F-010).
			language: () => void goto(resolve('/language'), { replaceState: true }),
			welcome: () => void goto(resolve('/welcome')),
			privacy: () => void goto(resolve('/privacy')),
			settings: () => void goto(resolve('/settings')),
			practice: (replace = false) => void goto(resolve('/practice'), { replaceState: replace }),
			progress: () => void goto(resolve('/progress')),
			practiceRun: (kind, lessonId) =>
				void goto(kind === 'lesson' ? resolve('/practice/lesson/[id]', { id: lessonId ?? '' }) : resolve('/practice/[kind]', { kind }))
		},
		checker: __FSLQ_CHECKER__ === 'standin' ? standInFromStorage : () => createWebChecker({ stats: previewLine(buildKind()) ? printStats : undefined })
	});
}
