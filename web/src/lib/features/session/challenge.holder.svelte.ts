// The Challenge state holder (S2-23, S3-13a; F-022, F-059, F-010, F-181, F-191, F-192, F-193; FR-31, FR-34, FR-35, FR-45,
// FR-48, FR-128, NFR-40): it plays a Challenge's saved run with core's engine, as the lesson holder does, and saves the run
// after every answer. Its camera item follows a passed quiz, before the result.
import { challengeStatus, closeCall } from '#lib/core/challenge.ts';
import type { Clock, Rng } from '#lib/core/clock.ts';
import { cameraSigns, type Content, type Topic } from '#lib/core/content.ts';
import { buildPlan, type Plan } from '#lib/core/engine/plan.ts';
import type { RunState, SavedRun } from '#lib/core/engine/state.ts';
import { advance, bestOf, resumeRun, runResult, settleQuiz, startRun } from '#lib/core/engine/step.ts';
import type { CardId, ChallengeId, FinalQuestId, LessonId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { gateOpen } from '#lib/core/rules/quizGate.ts';
import { cardStops } from '#lib/core/unlock.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import type { Store } from '#lib/data/store.ts';
import { lang, t } from '#lib/data/text.svelte.ts';
import type { SignCheckerFactory } from '#lib/signcheck/index.ts';
import { afterOutcome, cameraView, createCameraRun, outcomeNote, type CameraOutcome, type CameraView } from './camerarun.ts';
import type { ChallengeResultEvents, ChallengeResultState } from './ChallengeResultScreen.state.ts';
import type { ChallengeStartEvents, ChallengeStartState } from './ChallengeStartScreen.state.ts';
import type { Header } from './main.ts';
import type { MatchEvents } from './MatchScreen.state.ts';
import { answerPair, answerPick, cameraAfterQuiz, cameraItems, noteCameraSign, noteSigns, quizView, sameRun, type Answered, type Board, type QuizView } from './quizview.ts';
import type { WatchPickEvents } from './WatchPickScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type ChallengeDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	nav: { course(card: CardId): void; lesson(id: LessonId): void; challenge(id: ChallengeId): void; finalQuest(id: FinalQuestId): void };
	checker: SignCheckerFactory;
};
export type ChallengeView =
	| { screen: 'start'; state: ChallengeStartState; events: ChallengeStartEvents }
	| (Extract<QuizView, { screen: 'watch-pick' }> & { events: WatchPickEvents })
	| (Extract<QuizView, { screen: 'match' }> & { events: MatchEvents })
	| Exclude<CameraView, { screen: 'item-not-passed' }>
	| { screen: 'result'; state: ChallengeResultState; events: ChallengeResultEvents }
	| { screen: 'missing' }
	| { screen: 'store-failed' }
	| { screen: 'loading' };
export type ChallengeHolder = { readonly view: ChallengeView; start(): Promise<void>; stop(): void };

const findTopic = (c: Content, id: ChallengeId): Topic | undefined => [...c.topics.values()].find((tp) => tp.challenge.id === id);

export function createChallengeHolder(d: ChallengeDeps, id: ChallengeId): ChallengeHolder {
	const n = d.numbers;
	const camera = cameraSigns(d.content, buildKind());
	let failed = $state(false);
	let missing = $state(false);
	let begun = $state(false); // past the start screen
	let run = $state.raw<SavedRun>();
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let camTick = $state(0);
	let busy = false; // one event at a time: a second tap while a step saves is dropped
	let stopped = false;

	function beginCamera(plan: Plan, state: RunState) {
		if (stopped || state.phase !== 'camera') return;
		const s = plan.steps[state.index];
		if (s?.kind === 'camera') cameraRun.begin([...s.signs]);
	}

	/** From the settled result straight to the camera item (F-193): the run is saved at it first. */
	async function toCamera(plan: Plan, settled: RunState) {
		const moved = advance(plan, settled, { t: 'next' }, d.clock());
		await save(plan, moved);
		beginCamera(plan, moved);
	}

	// As the lesson holder's (S3-12a, S3-12b): each camera answer is saved, then the sign's note, then the best row.
	async function onOutcome(o: CameraOutcome) {
		try {
			await outcome(o);
		} catch (e) {
			// camerarun drops an item-over error: the item opens again, so Close and Skip for now stay on screen.
			if (o.t !== 'item-over' || stopped || !run) throw e;
			beginCamera(run.plan, run.state);
		}
	}
	async function outcome(o: CameraOutcome) {
		if (stopped || !run) return;
		const { plan, state } = run;
		const after = afterOutcome(plan, state, o, d.clock());
		// A Challenge closed by now is still saved to its end, so its best row is never late.
		await save(plan, after);
		const note = outcomeNote(o);
		if (note && 'sign' in o) await noteCameraSign(d.store, o.sign, note, d.clock());
		await d.store.best.save(id, bestOf(plan, after, n));
		if (o.t === 'item-over') beginCamera(plan, after);
	}

	// One camera run per run: Try again asks for the permission again (it never reuses the earlier yes).
	function newCameraRun() {
		const r = createCameraRun({ checker: d.checker, numbers: n, clock: d.clock, activity: 'challenge', onOutcome });
		r.onChange(() => {
			camTick += 1;
		});
		return r;
	}
	let cameraRun = newCameraRun();

	const fresh = (): SavedRun => {
		const plan = buildPlan({ activity: 'challenge', id, c: d.content, n, camera, rng: d.rng });
		return { plan, state: startRun(plan, d.clock()) };
	};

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
		if (!findTopic(d.content, id)) {
			missing = true; // an address anyone can type: no row is written for it
			return;
		}
		const row = await d.store.run.get(id);
		const made = fresh();
		const { phase, result } = row?.state ?? {};
		// A stored row is used only when it fits this Challenge (sameRun) and a result holds its result. Else it starts again.
		if (!sameRun(row, made.plan, d.content) || ((phase === 'result' || phase === 'done') && !result)) return void (run = made);
		// At its result the run was saved; its best may not have been (F-188). The merge is repeat-safe.
		if (phase === 'result' || phase === 'done') await d.store.best.save(id, bestOf(row.plan, row.state, n));
		if (stopped) return;
		let state = phase === 'result' || phase === 'done' ? row.state : resumeRun(row.plan, row.state, d.clock());
		// Closed on the passed screen of the item's last sign: the item is over, so the run moves past it.
		while (state.phase === 'camera') {
			const moved = advance(row.plan, state, { t: 'next' }, d.clock());
			if (moved === state) break;
			state = moved;
		}
		if (phase === 'camera' && state.phase === 'done') {
			// Its last item had passed: the run is saved as done, then its best row.
			await d.store.run.save(id, { plan: row.plan, state });
			await d.store.best.save(id, bestOf(row.plan, state, n));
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
	// next on the last item settles the quiz; the run is saved, holding what it added, and then the best (F-188).
	const next = () =>
		step(async ({ plan, state }) => {
			const now = d.clock();
			const settled = settleQuiz(plan, state, await d.store.best.get(id), n, now);
			if (settled === state) return save(plan, advance(plan, state, { t: 'next' }, now));
			await save(plan, settled);
			await d.store.best.save(id, bestOf(plan, settled, n));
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
	/** Leaving the result clears the run; Try again starts the same Challenge from its start screen (the best stays). */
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
			begun = false;
		});

	const stop = () => {
		stopped = true;
		cameraRun.stop();
	};

	function view(): ChallengeView {
		void camTick;
		if (failed) return { screen: 'store-failed' };
		if (missing) return { screen: 'missing' };
		const topic = findTopic(d.content, id);
		if (!run || !topic) return { screen: 'loading' };
		const { plan, state } = run;
		const l = lang();
		const course = () => d.nav.course(topic.card);
		const header: Header = {
			title: { typed: t('s10.challenge.of', { name: topic.name[l] }) },
			run: 'challenge',
			noCamera: plan.steps.some((s) => s.kind === 'camera') ? undefined : true,
			offline: !d.online(),
			backup: 'on-phone'
		};
		const quizSteps = plan.steps.filter((s) => s.kind === 'watch-pick' || s.kind === 'match').length;
		if (!begun) return { screen: 'start', state: { header, items: quizSteps }, events: { onClose: course, onStart: begin } };

		if (cameraRun.screen) {
			const onClose = () => {
				cameraRun.stop();
				course();
			};
			const cam = cameraView({ run: cameraRun, c: d.content, plan, state, header: { ...header, cameraOff: !cameraRun.cameraOn }, l, n, onClose });
			if (cam && cam.screen !== 'item-not-passed') return cam;
		}

		if (state.result && (state.phase === 'done' || (state.phase === 'result' && !cameraAfterQuiz(plan, state)))) {
			const r = runResult(plan, state, n);
			const items = cameraItems(plan, state);
			const passed = items.filter((i) => i.passed).length;
			// FR-35: completed at the pass mark with every camera item passed or skipped; mastered only when all are passed.
			const status = challengeStatus({
				locked: false,
				started: true,
				quizPassed: gateOpen(r.correct, r.total, n),
				signCheckPassed: items.length > 0 && passed === items.length,
				completed: gateOpen(r.correct, r.total, n) && items.every((i) => i.passed || i.skipped),
				cameraSigns: items.length
			});
			const stops = cardStops(d.content, topic.card);
			const after = stops[stops.findIndex((s) => s.id === id) + 1];
			const done = status === 'completed' || status === 'mastered';
			const name = after?.kind === 'lesson' ? d.content.lessons.get(after.id)?.name[l] : after && t('s10.final');
			const onContinue = () =>
				leave(() => (after?.kind === 'lesson' ? d.nav.lesson(after.id) : after?.kind === 'final' ? d.nav.finalQuest(after.id) : course()));
			return {
				screen: 'result',
				state: {
					header,
					result: status === 'mastered' ? 'mastered' : done ? 'completed' : 'not-completed',
					quiz: { n: r.correct, total: r.total },
					need: Array.from({ length: r.total + 1 }, (_, k) => k).find((k) => gateOpen(k, r.total, n)) ?? r.total,
					close: closeCall(r.correct, r.total, n),
					camera: { passed, skipped: items.filter((i) => i.skipped).length, total: items.length },
					...(state.result.pointsAdded > 0 ? { points: state.result.pointsAdded } : {}),
					// A first completion opened the next stop (FR-25); a replay opened nothing new.
					...(done && !state.result.again && name ? { opened: name } : {})
				},
				events: { onClose: () => leave(course), onContinue, onTryAgain: again, onMap: () => leave(course) }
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
			return view();
		},
		start,
		stop
	};
}
