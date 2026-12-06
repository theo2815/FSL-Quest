// The Final Quest state holder (S2-23; F-022, F-010, F-181; FR-31, FR-37, FR-38, FR-56, FR-58, FR-63, NFR-40): it plays
// a Final Quest's saved run with core's engine, as the lesson holder does, and saves the run after every answer.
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
import type { FinalQuestResultEvents, FinalQuestResultState } from './FinalQuestResultScreen.state.ts';
import type { FinalQuestStartEvents, FinalQuestStartState } from './FinalQuestStartScreen.state.ts';
import type { Header } from './main.ts';
import type { MatchEvents } from './MatchScreen.state.ts';
import { answerPair, answerPick, awardBadges, badgeWords, noteSigns, quizView, sameRun, type Answered, type Board, type QuizView } from './quizview.ts';
import type { WatchPickEvents } from './WatchPickScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type FinalQuestDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	nav: { course(card: CardId): void; certificate(card?: CardId): void };
};
export type FinalQuestView =
	| { screen: 'start'; state: FinalQuestStartState; events: FinalQuestStartEvents }
	| (Extract<QuizView, { screen: 'watch-pick' }> & { events: WatchPickEvents })
	| (Extract<QuizView, { screen: 'match' }> & { events: MatchEvents })
	| { screen: 'result'; state: FinalQuestResultState; events: FinalQuestResultEvents }
	| { screen: 'missing' }
	| { screen: 'loading' };
export type FinalQuestHolder = { readonly view: FinalQuestView; start(): Promise<void> };

const findCard = (c: Content, id: FinalQuestId): Card | undefined => [...c.cards.values()].find((k) => k.finalQuest.id === id);

export function createFinalQuestHolder(d: FinalQuestDeps, id: FinalQuestId): FinalQuestHolder {
	const n = d.numbers;
	const camera = cameraSigns(d.content, buildKind());
	let missing = $state(false);
	let begun = $state(false); // past the start screen
	let run = $state.raw<SavedRun>();
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let badges = $state.raw<readonly BadgeId[]>([]); // what this result earned
	let busy = false; // one event at a time: a second tap while a step saves is dropped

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

	async function start() {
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
	// next on the last item settles the quiz; the run is saved, holding what it added, then the best, then the badges.
	const next = () =>
		step(async ({ plan, state }) => {
			const now = d.clock();
			const settled = settleQuiz(plan, state, await d.store.best.get(id), n, now);
			if (settled === state) return save(plan, advance(plan, state, { t: 'next' }, now));
			await save(plan, settled);
			await d.store.best.save(id, bestOf(plan, settled, n));
			await reward(settled, false);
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
			await d.store.run.clear(id);
			go();
		});
	const again = () =>
		step(async () => {
			await d.store.run.clear(id);
			run = fresh();
			board = { step: -1, pairs: [] };
			badges = [];
			begun = false;
		});

	function view(): FinalQuestView {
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

		if ((state.phase === 'result' || state.phase === 'done') && state.result) {
			const r = runResult(plan, state, n);
			// A camera item counts as an item; a skipped one is not right (FR-38).
			const cams = plan.steps.flatMap((s, i) => (s.kind === 'camera' ? [state.answers.find((a) => a.step === i)] : []));
			const right = r.correct + cams.filter((a) => a?.right).length;
			const skipped = cams.filter((a) => a?.skipped).length;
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
					// shortcut: "Review my mistakes" does nothing until S2-25 adds Nav.practice
					onReview: () => {},
					onMap: () => leave(course)
				}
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
