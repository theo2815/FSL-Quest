// The Challenge state holder (S2-23; F-022, F-059, F-010, F-181; FR-31, FR-34, FR-35, FR-48, FR-128, NFR-40): it plays a
// Challenge's saved run with core's engine, as the lesson holder does, and saves the run after every answer.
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
import type { ChallengeResultEvents, ChallengeResultState } from './ChallengeResultScreen.state.ts';
import type { ChallengeStartEvents, ChallengeStartState } from './ChallengeStartScreen.state.ts';
import type { Header } from './main.ts';
import type { MatchEvents } from './MatchScreen.state.ts';
import { answerPair, answerPick, noteSigns, quizView, sameRun, type Answered, type Board, type QuizView } from './quizview.ts';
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
};
export type ChallengeView =
	| { screen: 'start'; state: ChallengeStartState; events: ChallengeStartEvents }
	| (Extract<QuizView, { screen: 'watch-pick' }> & { events: WatchPickEvents })
	| (Extract<QuizView, { screen: 'match' }> & { events: MatchEvents })
	| { screen: 'result'; state: ChallengeResultState; events: ChallengeResultEvents }
	| { screen: 'missing' }
	| { screen: 'loading' };
export type ChallengeHolder = { readonly view: ChallengeView; start(): Promise<void> };

const findTopic = (c: Content, id: ChallengeId): Topic | undefined => [...c.topics.values()].find((tp) => tp.challenge.id === id);

export function createChallengeHolder(d: ChallengeDeps, id: ChallengeId): ChallengeHolder {
	const n = d.numbers;
	const camera = cameraSigns(d.content, buildKind());
	let missing = $state(false);
	let begun = $state(false); // past the start screen
	let run = $state.raw<SavedRun>();
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let busy = false; // one event at a time: a second tap while a step saves is dropped

	const fresh = (): SavedRun => {
		const plan = buildPlan({ activity: 'challenge', id, c: d.content, n, camera, rng: d.rng });
		return { plan, state: startRun(plan, d.clock()) };
	};

	async function start() {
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
		run = phase === 'result' || phase === 'done' ? row : { plan: row.plan, state: resumeRun(row.plan, row.state, d.clock()) };
		begun = true;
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
			await d.store.run.clear(id);
			go();
		});
	const again = () =>
		step(async () => {
			await d.store.run.clear(id);
			run = fresh();
			board = { step: -1, pairs: [] };
			begun = false;
		});

	function view(): ChallengeView {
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

		if ((state.phase === 'result' || state.phase === 'done') && state.result) {
			const r = runResult(plan, state, n);
			const cams = plan.steps.flatMap((s, i) => (s.kind === 'camera' ? [state.answers.find((a) => a.step === i)] : []));
			const passed = cams.filter((a) => a?.right).length;
			const status = challengeStatus({
				locked: false,
				started: true,
				quizPassed: gateOpen(r.correct, r.total, n),
				signCheckPassed: cams.length > 0 && passed === cams.length,
				completed: gateOpen(r.correct, r.total, n) && cams.every((a) => a),
				cameraSigns: cams.length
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
					camera: { passed, skipped: cams.filter((a) => a?.skipped).length, total: cams.length },
					...(state.result.pointsAdded > 0 ? { points: state.result.pointsAdded } : {}),
					// A first completion opened the next stop (FR-25); a replay opened nothing new.
					...(done && !state.result.again && name ? { opened: name } : {})
				},
				events: { onClose: () => leave(course), onContinue, onTryAgain: again, onMap: () => leave(course) }
			};
		}
		const q = quizView({ c: d.content, plan, state, board, header, l });
		if (!q) return { screen: 'loading' }; // a camera step: S3 adds its view
		return q.screen === 'watch-pick'
			? { ...q, events: { onClose: course, onPick: pick, onNext: next } }
			: { ...q, events: { onClose: course, onPick: pair, onNext: next } };
	}

	return {
		get view() {
			return view();
		},
		start
	};
}
