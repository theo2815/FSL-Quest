// The Final Quest state holder (S2-23, S3-13a; F-022, F-010, F-181, F-191, F-192, F-193; FR-31, FR-37, FR-38, FR-44,
// FR-56, FR-58, FR-63, NFR-40): it plays a Final Quest's saved run with core's engine, as the lesson holder does, and saves
// the run after every answer. Its camera items follow the quiz, before the result.
import type { Clock, Rng } from '#lib/core/clock.ts';
import { cameraSigns, type Card, type Content } from '#lib/core/content.ts';
import { buildPlan, type Plan } from '#lib/core/engine/plan.ts';
import type { RunState, SavedRun } from '#lib/core/engine/state.ts';
import { advance, bestOf, resumeRun, runResult, settleQuiz, startRun } from '#lib/core/engine/step.ts';
import { finalQuestPassed } from '#lib/core/finalQuest.ts';
import type { BadgeId, CardId, FinalQuestId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import type { Store } from '#lib/data/store.ts';
import { lang, t } from '#lib/data/text.svelte.ts';
import type { SignCheckerFactory } from '#lib/signcheck/index.ts';
import { afterOutcome, cameraView, createCameraRun, outcomeNote, type CameraOutcome, type CameraView } from './camerarun.ts';
import type { FinalQuestResultEvents, FinalQuestResultState } from './FinalQuestResultScreen.state.ts';
import type { FinalQuestStartEvents, FinalQuestStartState } from './FinalQuestStartScreen.state.ts';
import type { Header } from './main.ts';
import type { MatchEvents } from './MatchScreen.state.ts';
import {
	answerPair,
	answerPick,
	awardBadges,
	badgeWords,
	cameraAfterQuiz,
	cameraItems,
	noteCameraSign,
	noteSigns,
	quizView,
	sameRun,
	type Answered,
	type Board,
	type QuizView
} from './quizview.ts';
import type { WatchPickEvents } from './WatchPickScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type FinalQuestDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	nav: { course(card: CardId): void; certificate(card?: CardId): void; practiceRun(kind: 'mistakes'): void };
	checker: SignCheckerFactory;
};
export type FinalQuestView =
	| { screen: 'start'; state: FinalQuestStartState; events: FinalQuestStartEvents }
	| (Extract<QuizView, { screen: 'watch-pick' }> & { events: WatchPickEvents })
	| (Extract<QuizView, { screen: 'match' }> & { events: MatchEvents })
	| CameraView
	| { screen: 'result'; state: FinalQuestResultState; events: FinalQuestResultEvents }
	| { screen: 'missing' }
	| { screen: 'store-failed' }
	| { screen: 'loading' };
export type FinalQuestHolder = { readonly view: FinalQuestView; start(): Promise<void>; stop(): void };

const findCard = (c: Content, id: FinalQuestId): Card | undefined => [...c.cards.values()].find((k) => k.finalQuest.id === id);

export function createFinalQuestHolder(d: FinalQuestDeps, id: FinalQuestId): FinalQuestHolder {
	const n = d.numbers;
	const camera = cameraSigns(d.content, buildKind());
	let failed = $state(false);
	let missing = $state(false);
	let begun = $state(false); // past the start screen
	let run = $state.raw<SavedRun>();
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let badges = $state.raw<readonly BadgeId[]>([]); // what this result earned
	let camTick = $state(0);
	let held = $state.raw<FinalQuestView>(); // the last screen, kept while the run's end is saved: no result before its badges (FR-58)
	let atCamera: FinalQuestView | undefined; // the camera screen as last drawn
	let busy = false; // one event at a time: a second tap while a step saves is dropped
	let stopped = false;
	let asked = -1; // the plan step of the camera item on screen

	function beginCamera(plan: Plan, state: RunState) {
		if (stopped || state.phase !== 'camera') return;
		const s = plan.steps[state.index];
		if (s?.kind !== 'camera') return;
		asked = state.index;
		cameraRun.begin([...s.signs]);
	}

	/** From the settled result straight to the first camera item (F-193): the run is saved at it first. */
	async function toCamera(plan: Plan, settled: RunState) {
		const moved = advance(plan, settled, { t: 'next' }, d.clock());
		await save(plan, moved);
		beginCamera(plan, moved);
	}

	// As the lesson holder's (S3-12a, S3-12b): each camera answer is saved, then the sign's note, then the best row. A third
	// miss ends the item not passed and the quest moves on (FR-44).
	async function onOutcome(o: CameraOutcome) {
		if (o.t === 'item-over') held = atCamera;
		try {
			await outcome(o);
		} catch (e) {
			// camerarun drops an item-over error: the item opens again, so Close and Skip for now stay on screen.
			if (o.t !== 'item-over' || stopped || !run) throw e;
			beginCamera(run.plan, run.state);
		} finally {
			if (o.t === 'item-over') held = undefined; // also when a save failed: it never holds the result back
		}
	}
	async function outcome(o: CameraOutcome) {
		if (stopped || !run) return;
		const { plan, state } = run;
		// A third miss saves the run at the next item first: a Skip tapped before its best row is saved is still for the
		// item on screen, so it never skips a sign the learner has not seen (FR-45).
		const after = state.index === asked ? afterOutcome(plan, state, o, d.clock()) : state;
		// A quest closed by now is still saved to its end, so its best row and badges are never late (FR-58).
		await save(plan, after);
		const note = outcomeNote(o);
		if (note && 'sign' in o) await noteCameraSign(d.store, o.sign, note, d.clock());
		await d.store.best.save(id, bestOf(plan, after, n));
		if (o.t !== 'item-over') return;
		if (after.phase === 'camera') beginCamera(plan, after);
		else if (after.phase === 'done') {
			// The camera items can pass the quest only now: keep the badges of the quiz result, add the new ones.
			const earlier = badges;
			await reward(after, false);
			badges = [...earlier, ...badges];
		}
	}

	// One camera run per run: Try again asks for the permission again (it never reuses the earlier yes).
	function newCameraRun() {
		const r = createCameraRun({ checker: d.checker, numbers: n, clock: d.clock, activity: 'final', onOutcome });
		r.onChange(() => {
			camTick += 1;
			if (r.screen) atCamera = view();
		});
		return r;
	}
	let cameraRun = newCameraRun();

	const fresh = (): SavedRun => {
		const plan = buildPlan({ activity: 'final', id, c: d.content, n, camera, rng: d.rng });
		return { plan, state: startRun(plan, d.clock()) };
	};

	/** The badges a settled result earned, written once (FR-58, F-022). Reopened, they are the ones written at its settle
	 * time, so a run killed between its saves shows the same result (F-188). */
	async function reward(settled: RunState, reopened: boolean) {
		const earned = await awardBadges(d, camera, settled.savedAt);
		badges = reopened ? (await d.store.badges.all()).filter((b) => b.at === settled.savedAt).map((b) => b.id) : earned;
	}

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
		if (!findCard(d.content, id)) {
			missing = true; // an address anyone can type: no row is written for it
			return;
		}
		const row = await d.store.run.get(id);
		const made = fresh();
		const { phase, result } = row?.state ?? {};
		// A stored row is used only when it fits this Final Quest (sameRun) and a result holds its result. Else it starts again.
		if (!sameRun(row, made.plan, d.content) || ((phase === 'result' || phase === 'done') && !result)) return void (run = made);
		if (phase === 'result' || phase === 'done') {
			// At its result the run was saved; its best may not have been (F-188). The merge is repeat-safe.
			await d.store.best.save(id, bestOf(row.plan, row.state, n));
			await reward(row.state, true);
		}
		if (stopped) return;
		let state = phase === 'result' || phase === 'done' ? row.state : resumeRun(row.plan, row.state, d.clock());
		// Closed on the passed screen of an item's sign: the item is over, so the run moves past it.
		while (state.phase === 'camera') {
			const moved = advance(row.plan, state, { t: 'next' }, d.clock());
			if (moved === state) break;
			state = moved;
		}
		if (phase === 'camera' && state.phase === 'done') {
			// Its last item had passed: the run is saved as done, then its best row and its badges.
			await d.store.run.save(id, { plan: row.plan, state });
			await d.store.best.save(id, bestOf(row.plan, state, n));
			await reward(state, false);
		}
		run = { plan: row.plan, state };
		begun = true;
		if (cameraAfterQuiz(row.plan, state)) await toCamera(row.plan, state);
		else beginCamera(row.plan, state); // the permission screen shows again
	}

	function step(f: (r: SavedRun) => Promise<void>): void {
		if (busy || !run) return;
		busy = true;
		void f(run)
			.catch((e) => {
				// Saved at its quiz result but not on to its camera item: the failed card, whose Try again opens it from there.
				if (!run || !cameraAfterQuiz(run.plan, run.state)) throw e;
				failed = true;
			})
			.finally(() => (busy = false));
	}

	/** The run is saved before the screen changes (NFR-40). */
	async function save(plan: Plan, state: RunState, b: Board = board) {
		await d.store.run.save(id, { plan, state });
		board = b;
		run = { plan, state };
	}

	async function answered(plan: Plan, a: Answered) {
		await noteSigns(d.store, a.notes, d.clock());
		await save(plan, a.after, a.board);
	}

	const begin = () =>
		step(async ({ plan, state }) => {
			await save(plan, state);
			begun = true;
		});
	// next on the last item settles the quiz; the run is saved, holding what it added, then the best, then the badges.
	const next = () =>
		step(async ({ plan, state }) => {
			const now = d.clock();
			const settled = settleQuiz(plan, state, await d.store.best.get(id), n, now);
			if (settled === state) return save(plan, advance(plan, state, { t: 'next' }, now));
			if (!cameraAfterQuiz(plan, settled)) held = view();
			try {
				await save(plan, settled);
				await d.store.best.save(id, bestOf(plan, settled, n));
				await reward(settled, false);
			} finally {
				held = undefined;
			}
			if (cameraAfterQuiz(plan, settled)) await toCamera(plan, settled);
		});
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
	/** Leaving the result clears the run; Try again starts the same Final Quest from its start screen (the best stays). */
	const leave = (go: () => void) =>
		step(async () => {
			cameraRun.stop();
			await d.store.run.clear(id);
			go();
		});
	const again = () =>
		step(async () => {
			cameraRun.stop();
			cameraRun = newCameraRun();
			await d.store.run.clear(id);
			run = fresh();
			board = { step: -1, pairs: [] };
			badges = [];
			begun = false;
		});

	const stop = () => {
		stopped = true;
		cameraRun.stop();
	};

	function view(): FinalQuestView {
		void camTick;
		if (failed) return { screen: 'store-failed' };
		if (missing) return { screen: 'missing' };
		const card = findCard(d.content, id);
		if (!run || !card) return { screen: 'loading' };
		const { plan, state } = run;
		const l = lang();
		const course = () => d.nav.course(card.id);
		const header: Header = {
			title: { typed: `${t('s10.final')} · ${card.name[l]}` },
			run: 'final',
			noCamera: plan.steps.some((s) => s.kind === 'camera') ? undefined : true,
			offline: !d.online(),
			backup: 'on-phone'
		};
		const items = plan.steps.filter((s) => s.kind !== 'note' && s.kind !== 'sign').length;
		const need = (total: number) => Array.from({ length: total + 1 }, (_, k) => k).find((k) => finalQuestPassed(k, total, n)) ?? total;
		if (!begun)
			return {
				screen: 'start',
				// A guest is told now that the certificate needs an account (FR-63); S2 has no account, so always a guest.
				state: { header, card: `course.${card.id}`, items, pass: need(items), guest: true },
				events: { onClose: course, onStart: begin }
			};

		if (cameraRun.screen) {
			const onClose = () => {
				cameraRun.stop();
				course();
			};
			const shown = cameraRun.screen.kind === 'not-passed' ? { ...state, index: state.index - 1 } : state;
			const cam = cameraView({ run: cameraRun, c: d.content, plan, state: shown, header: { ...header, cameraOff: !cameraRun.cameraOn }, l, n, onClose });
			if (cam) return cam;
		}

		if (state.result && (state.phase === 'done' || (state.phase === 'result' && !cameraAfterQuiz(plan, state)))) {
			const r = runResult(plan, state, n);
			// A camera item counts as an item; a skipped one is not right (FR-38).
			const cams = cameraItems(plan, state);
			const right = r.correct + cams.filter((i) => i.passed).length;
			const skipped = cams.filter((i) => i.skipped).length;
			const words = badges.map(badgeWords);
			return {
				screen: 'result',
				state: {
					header,
					passed: finalQuestPassed(right, items, n),
					items: { n: right, total: items },
					need: need(items),
					...(skipped ? { skipped } : {}),
					...(state.result.pointsAdded > 0 ? { points: state.result.pointsAdded } : {}),
					...(words.length ? { badges: words } : {}),
					guest: true
				},
				events: {
					onClose: () => leave(course),
					onCertificate: () => leave(() => d.nav.certificate(card.id)),
					onTryAgain: again,
					onReview: () => leave(() => d.nav.practiceRun('mistakes')),
					onMap: () => leave(course)
				}
			};
		}
		if (state.phase === 'result') return { screen: 'loading' }; // on its way to the camera item
		const q = quizView({ c: d.content, plan, state, board, header, l });
		if (!q) return { screen: 'loading' };
		return q.screen === 'watch-pick'
			? { ...q, events: { onClose: course, onPick: pick, onNext: next } }
			: { ...q, events: { onClose: course, onPick: pair, onNext: next } };
	}

	return {
		get view() {
			return held ?? view();
		},
		start,
		stop
	};
}
