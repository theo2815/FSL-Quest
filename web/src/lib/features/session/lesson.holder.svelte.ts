// The lesson state holder (S2-10; F-010, F-187, F-188; NFR-40): it plays a lesson's saved run with core's engine, saves
// the run after every step and gives the screen to draw, with ready words and its events. The rules stay in core.
import type { Clock, Rng } from '#lib/core/clock.ts';
import { cameraSigns, type Content, type Sign } from '#lib/core/content.ts';
import { buildPlan, type Plan } from '#lib/core/engine/plan.ts';
import type { RunState, SavedRun } from '#lib/core/engine/state.ts';
import { advance, bestOf, resumeRun, runResult, settleQuiz, startRun } from '#lib/core/engine/step.ts';
import type { BadgeId, CardId, LessonId, SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { gateOpen } from '#lib/core/rules/quizGate.ts';
import { CARDS, cardUnlocked } from '#lib/core/unlock.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import { findLesson, findSign, howTo, meaning } from '#lib/data/content.ts';
import { paused, setPaused } from '#lib/data/motion.svelte.ts';
import type { Store } from '#lib/data/store.ts';
import { LANGS, lang, t } from '#lib/data/text.svelte.ts';
import type { SignCheckerFactory } from '#lib/signcheck/index.ts';
import { afterOutcome, cameraView, createCameraRun, outcomeNote, type CameraOutcome, type CameraView } from './camerarun.ts';
import type { LearnEvents, LearnState } from './LearnScreen.state.ts';
import type { LessonIntroEvents, LessonIntroState } from './LessonIntroScreen.state.ts';
import type { LessonSummaryEvents, LessonSummaryState } from './LessonSummaryScreen.state.ts';
import { lessonHeader } from './main.ts';
import type { MatchEvents, MatchState } from './MatchScreen.state.ts';
import type { NewBadgeEvents, NewBadgeState } from './NewBadgeSheet.state.ts';
import type { QuizResultEvents, QuizResultState } from './QuizResultScreen.state.ts';
import { answerPair, answerPick, awardBadges, badgeWords, noteCameraSign, noteSigns, picture, quizView, sameRun, type Answered, type Board } from './quizview.ts';
import type { SkippedEvents, SkippedState } from './SkippedScreen.state.ts';
import type { WatchPickEvents, WatchPickState } from './WatchPickScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type LessonDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	nav: { home(replace?: boolean): void };
	checker: SignCheckerFactory;
};
export type LessonView =
	| { screen: 'intro'; state: LessonIntroState; events: LessonIntroEvents }
	| { screen: 'learn'; state: LearnState; events: LearnEvents }
	| { screen: 'watch-pick'; state: WatchPickState; events: WatchPickEvents }
	| { screen: 'match'; state: MatchState; events: MatchEvents }
	| { screen: 'quiz-result'; state: QuizResultState; events: QuizResultEvents }
	| Exclude<CameraView, { screen: 'item-not-passed' }>
	| { screen: 'skipped'; state: SkippedState; events: SkippedEvents }
	| { screen: 'summary'; state: LessonSummaryState; events: LessonSummaryEvents; sheet?: { state: NewBadgeState; events: NewBadgeEvents } }
	| { screen: 'missing' }
	| { screen: 'store-failed' }
	| { screen: 'loading' };
export type LessonHolder = { readonly view: LessonView; start(): Promise<void>; stop(): void };

/** Lessons left while their end was being saved or on the skipped screen: their summary was never seen, so it still names
 * what it earned. Kept while the page is open; a closed tab forgets it. */
// eslint-disable-next-line svelte/prefer-svelte-reactivity -- never drawn
const unseen = new Set<LessonId>();

export function createLessonHolder(d: LessonDeps, id: LessonId): LessonHolder {
	const n = d.numbers;
	const camera = cameraSigns(d.content, buildKind());
	let failed = $state(false);
	let missing = $state(false);
	let run = $state.raw<SavedRun>();
	let best = $state.raw<Best>(); // the merged best, from the quiz result on
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let resumed = $state(false);
	let half = $state(false);
	let rewards = $state.raw<{ badges: readonly BadgeId[]; cards: readonly CardId[] }>({ badges: [], cards: [] }); // this run's
	let sheet = $state(false);
	let skippedShown = $state(false);
	let camTick = $state(0);
	let held = $state.raw<LessonView>(); // the last screen, kept while the run's end is saved: no summary before its badges (FR-58)
	let atCamera: LessonView | undefined; // the camera screen as last drawn
	let busy = false; // one event at a time: a second tap while a step saves is dropped
	let stopped = false;

	function beginCameraIfNeeded(plan: Plan, state: RunState) {
		if (stopped || state.phase !== 'camera') return;
		const s = plan.steps[state.index];
		if (s?.kind === 'camera') cameraRun.begin([...s.signs]);
	}

	async function onOutcome(o: CameraOutcome) {
		if (o.t === 'item-over') held = atCamera;
		try {
			await outcome(o);
		} catch (e) {
			// camerarun drops an item-over error: the item opens again, so Close and Skip for now stay on screen.
			if (o.t !== 'item-over' || stopped || !run) throw e;
			beginCameraIfNeeded(run.plan, run.state);
		} finally {
			if (o.t === 'item-over') held = undefined; // also when a save failed: it never holds the summary back
		}
	}
	async function outcome(o: CameraOutcome) {
		if (stopped || !run) return;
		const { plan, state } = run;
		const after = afterOutcome(plan, state, o, d.clock());
		// A lesson closed by now is still saved to its end, so its badges are never late (FR-58).
		await save(plan, after);
		// The skipped screen shows while the rest is saved; a Continue tapped on it by then leads to the summary after that.
		if (o.t === 'item-over' && after.phase === 'done' && after.answers.some((a) => a.skipped)) {
			skippedShown = true;
			held = view();
		}
		const note = outcomeNote(o);
		if (note && 'sign' in o) await noteCameraSign(d.store, o.sign, note, d.clock());
		// The best row after every camera answer: a skip or a pass completes the lesson even if the tab closes next (F-194).
		best = await d.store.best.save(id, bestOf(plan, after, n));
		if (o.t === 'item-over') {
			if (after.phase === 'camera') {
				beginCameraIfNeeded(plan, after);
			} else if (after.phase === 'done') {
				// A lesson with a camera step is completed only now: keep the badges of the quiz result, add the new ones (F-200).
				const earlier = rewards;
				await reward(after, false);
				rewards = { badges: [...earlier.badges, ...rewards.badges], cards: rewards.cards };
			}
		}
	}

	const cameraRun = createCameraRun({ checker: d.checker, numbers: n, clock: d.clock, activity: 'lesson', onOutcome });
	cameraRun.onChange(() => {
		camTick += 1;
		if (cameraRun.screen) atCamera = view();
	});

	/** Opens from what is saved; rows that cannot be read show the failed card, whose Try again starts here again. */
	async function start() {
		failed = false;
		try {
			await d.store.check();
			await open();
		} catch {
			failed = true;
		}
	}

	async function open() {
		if (stopped) return;
		if (!findLesson(d.content, id)) {
			missing = true; // an address anyone can type: no row is written for it
			return;
		}
		const row = await d.store.run.get(id);
		if (stopped) return;
		const owed = unseen.has(id);
		const now = d.clock();
		const plan = buildPlan({ activity: 'lesson', id, c: d.content, n, camera, rng: d.rng });
		// A stored row is used only when it fits this lesson (sameRun) and a result or summary holds its result. Else the
		// lesson starts again.
		const { phase, result, index } = row?.state ?? {};
		const usable = sameRun(row, plan, d.content) && (phase === 'done' ? result?.passed && index === plan.steps.length : phase !== 'result' || result);
		if (!usable) {
			run = { plan, state: startRun(plan, now) };
			return;
		}
		// From its result on the run was saved; its best may not have been (F-188). The merge is repeat-safe, so it is
		// saved again. A retry that kept an earlier result is not settled yet, so it writes nothing.
		if (phase === 'result' || phase === 'camera' || phase === 'done') best = await d.store.best.save(id, bestOf(row.plan, row.state, n));
		if (stopped) return;
		if (phase === 'result') await reward(row.state, true); // the summary is not shown yet: its rewards are rebuilt
		if (stopped) return;
		if (row.state.phase === 'done') {
			// Its badges may not have been saved, as its best above. Only a summary never seen names its cards (FR-59).
			await reward(row.state, owed);
			if (!owed) rewards = { ...rewards, cards: [] };
			if (stopped) return;
			run = row; // shown again as its summary, never resumed as a lesson
		} else {
			let nextState = resumeRun(row.plan, row.state, now);
			// If the learner closed on SignPassedScreen after passing the step, advance past already-finished camera steps.
			while (nextState.phase === 'camera') {
				const moved = advance(row.plan, nextState, { t: 'next' }, now);
				if (moved === nextState) break;
				nextState = moved;
			}
			if (phase === 'camera' && nextState.phase === 'done') {
				// Completed only as it reopens: its rewards are given now, then the run is saved as done, so they are named once.
				await reward(nextState, false);
				if (stopped) return;
				await d.store.run.save(id, { plan: row.plan, state: nextState });
				if (stopped) return;
			}
			run = { plan: row.plan, state: nextState };
			resumed = nextState.phase !== 'done';
			beginCameraIfNeeded(row.plan, nextState);
		}
		unseen.delete(id); // only now: an open that failed has shown nothing
	}

	function step(f: (r: SavedRun) => Promise<void>): void {
		if (busy || !run) return;
		busy = true;
		void f(run).finally(() => (busy = false));
	}

	/** The run is saved before the screen changes (NFR-40). */
	async function save(plan: Plan, state: RunState, b: Board = board) {
		await d.store.run.save(id, { plan, state });
		board = b;
		run = { plan, state };
		resumed = false;
	}

	/** An answer: the signs' notes, then the run is saved before the screen changes. */
	async function answered(plan: Plan, a: Answered) {
		await noteSigns(d.store, a.notes, d.clock());
		await save(plan, a.after, a.board);
	}

	// next settles the quiz first; at the result the run is saved, holding what it added, and then the best (F-188). Then
	// the rewards: the cards this result opened (FR-59, F-061) and the badges it earned (FR-58, F-022).
	const next = () =>
		step(async ({ plan, state }) => {
			const now = d.clock();
			const settled = settleQuiz(plan, state, await d.store.best.get(id), n, now);
			if (stopped) return;
			if (settled === state) {
				const after = advance(plan, state, { t: 'next' }, now);
				await save(plan, after);
				if (stopped) return;
				beginCameraIfNeeded(plan, after);
				return;
			}
			await save(plan, settled); // from here on also when the lesson is closed, as in outcome()
			best = await d.store.best.save(id, bestOf(plan, settled, n));
			await reward(settled, false);
		});

	/** What a settled result earned: the badges it wrote, and on a first completion the cards it opened. Reopened at its
	 * result, the same from the stored rows (F-188): the badges written at its settle time. Writing badges is repeat-safe. */
	async function reward(settled: RunState, reopened: boolean) {
		const at = settled.savedAt;
		const earned = await awardBadges(d, camera, at);
		const all = await d.store.best.all();
		// S3-12b runs this again after the last camera step: a lesson with a camera step is completed only then, so the cards
		// it opens and the badges its camera tries earn are known only then.
		// eslint-disable-next-line svelte/prefer-svelte-reactivity -- a local copy, read once and never kept
		const without = new Map(all);
		without.delete(id);
		rewards = {
			badges: reopened ? (await d.store.badges.all()).filter((b) => b.at === at).map((b) => b.id) : earned,
			cards: settled.result?.again ? [] : CARDS.filter((card) => !cardUnlocked(card, without, d.content, n) && cardUnlocked(card, all, d.content, n))
		};
	}
	const back = () => step(({ plan, state }) => save(plan, advance(plan, state, { t: 'back' }, d.clock())));

	const pick = (index: number) =>
		step(async ({ plan, state }) => {
			const a = answerPick(plan, state, index, d.clock());
			if (a) await answered(plan, a);
		});

	const pair = (side: 'sign' | 'meaning', index: number) =>
		step(async ({ plan, state }) => {
			const a = answerPair(plan, state, board, side, index, d.clock());
			if (a?.done) await answered(plan, a.done);
			else if (a) board = a.board;
		});

	const close = () => d.nav.home();
	const leaveCamera = () => {
		if (held || skippedShown) unseen.add(id);
		cameraRun.stop();
	};
	const closeCamera = () => {
		leaveCamera();
		close();
	};
	const stop = () => {
		stopped = true;
		leaveCamera();
	};

	function view(): LessonView {
		void camTick;
		if (failed) return { screen: 'store-failed' };
		if (missing) return { screen: 'missing' };
		const lesson = findLesson(d.content, id);
		if (!run || !lesson) return { screen: 'loading' };
		const { plan, state } = run;
		const l = lang();
		const sign = (s: SignId) => findSign(d.content, s) as Sign; // the row was checked against the content at start
		const at = plan.steps[state.index];
		const header = (part: 0 | 1 | 2) =>
			lessonHeader({
				name: lesson.name[l],
				part,
				noCamera: !plan.steps.some((s) => s.kind === 'camera'),
				offline: !d.online(),
				...(part === 2 ? { cameraOff: !cameraRun.cameraOn } : {})
			});
		const result = state.result;

		if (cameraRun.screen) {
			const cam = cameraView({
				run: cameraRun,
				c: d.content,
				plan,
				state,
				header: header(2),
				l,
				n,
				onClose: closeCamera
			});
			if (cam && cam.screen !== 'item-not-passed') return cam;
		}
		if (skippedShown) {
			const topic = d.content.topics.get(lesson.topic);
			const place = topic?.lessons.indexOf(id) ?? -1;
			return {
				screen: 'skipped',
				state: { header: header(2), lesson: place + 1 },
				events: { onClose: closeCamera, onContinue: () => (skippedShown = false) }
			};
		}

		if (state.phase === 'done' && result) {
			const r = runResult(plan, state, n);
			const topic = d.content.topics.get(lesson.topic);
			const place = topic?.lessons.indexOf(id) ?? -1;
			const after = topic && findLesson(d.content, topic.lessons[place + 1] ?? '');
			const badges = rewards.badges.map(badgeWords);
			return {
				screen: 'summary',
				state: {
					header: header(1),
					lesson: place + 1,
					again: result.again,
					mastered: r.status === 'mastered',
					stars: (best?.stars ?? result.stars) as 1 | 2 | 3,
					...(result.pointsAdded > 0 ? { points: result.pointsAdded } : {}),
					...(badges.length ? { badges } : {}),
					...(rewards.cards.length ? { cardsOpened: rewards.cards.map((card) => d.content.cards.get(card)?.name[l] ?? '') } : {}),
					next: after ? after.name[l] : t('s24c.challenge', { topic: topic?.name[l] ?? '' }),
					opened: !result.again
				},
				events: {
					onClose: close,
					onContinue: () =>
						step(async () => {
							await d.store.run.clear(id);
							d.nav.home(true); // replaces the lesson in the history, so Back from Home never returns to it
						}),
					onSeeBadge: () => (sheet = true)
				},
				...(sheet && badges.length ? { sheet: { state: { badges }, events: { onOk: () => (sheet = false) } } } : {})
			};
		}
		if (state.phase === 'result' && result) {
			const r = runResult(plan, state, n);
			const need = Array.from({ length: r.total + 1 }, (_, k) => k).find((k) => gateOpen(k, r.total, n)) ?? r.total;
			const passed = result.passed ? { stars: result.stars as 1 | 2 | 3, ...(result.pointsAdded > 0 ? { points: result.pointsAdded } : {}) } : undefined;
			return {
				screen: 'quiz-result',
				state: { header: header(1), right: r.correct, total: r.total, need, passed },
				events: { onClose: close, onRetry: next, onReview: back, onGo: next }
			};
		}
		if (at?.kind === 'note') return { screen: 'intro', state: { header: header(0), note: lesson.intro?.note[l] }, events: { onClose: close, onStart: next } };
		if (at?.kind === 'sign') {
			const s = sign(at.sign);
			const cards = plan.steps.filter((x) => x.kind === 'sign');
			const count = { n: cards.indexOf(at) + 1, total: cards.length };
			const learnPhoto = !s.media?.video && (s.kind === 'still-letter' || !!s.media?.photo);
			const learnLabel = learnPhoto ? t('s12.photo', { sign: meaning(s, l) }) : t('s13.media', { n: count.n });
			return {
				screen: 'learn',
				state: {
					header: header(0),
					count,
					sign: {
						id: s.id,
						word: meaning(s, l),
						others: LANGS.filter((x) => x !== l).map((x) => meaning(s, x)) as [string, string],
						...picture(s, learnLabel, l, 'learn'),
						also: s.also?.[l],
						howTo: howTo(s, l),
						mistake: s.mistake[l],
						tip: s.tip?.[l],
						video: s.media?.video
					},
					half: !learnPhoto && half,
					resumed
				},
				events: { onClose: close, onNext: next, onBack: back, onHalf: () => (half = !half), onPause: () => setPaused(!paused()), onTryAgain: () => {} }
			};
		}
		const q = quizView({ c: d.content, plan, state, board, header: header(1), l });
		if (!q) return { screen: 'loading' };
		return q.screen === 'watch-pick'
			? { ...q, events: { onClose: close, onPick: pick, onNext: next } }
			: { ...q, events: { onClose: close, onPick: pair, onNext: next } };
	}

	return {
		get view() {
			return held ?? view();
		},
		start,
		stop
	};
}
