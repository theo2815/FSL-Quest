// The practice run holder (S2-25; F-037, F-048, F-183; FR-66 to FR-69): plays one practice set with core's engine. A
// set is never saved and never writes a best row: closing it and coming back starts a new set. Each answer updates the
// sign's note, so a miss joins "Review my mistakes" and a right answer takes the sign out. It lives in `session` because
// it uses the quiz screens' code (quizview.ts); a feature never uses another feature. Its camera steps follow its questions
// (S3-13b, F-197): a camera answer updates the sign's note like a quiz answer, and nothing else is written.
import type { Clock, Rng } from '#lib/core/clock.ts';
import { cameraSigns, type Content } from '#lib/core/content.ts';
import { buildPlan, type Plan } from '#lib/core/engine/plan.ts';
import type { RunState } from '#lib/core/engine/state.ts';
import { advance, runResult, settleQuiz, startRun } from '#lib/core/engine/step.ts';
import type { LessonId, SignId } from '#lib/core/ids.ts';
import { mistakeSet } from '#lib/core/notes.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { practiceInput, practiceLessons, practiceSigns, type PracticeKind } from '#lib/core/practice.ts';
import { buildKind } from '#lib/data/buildKind.ts';
import type { Store } from '#lib/data/store.ts';
import { lang } from '#lib/data/text.svelte.ts';
import type { SignCheckerFactory } from '#lib/signcheck/index.ts';
import { afterOutcome, cameraView, createCameraRun, outcomeNote, type CameraOutcome, type CameraView } from './camerarun.ts';
import type { Header } from './main.ts';
import type { MatchEvents } from './MatchScreen.state.ts';
import { answerPair, answerPick, cameraAfterQuiz, noteCameraSign, noteSigns, quizView, type Answered, type Board, type QuizView } from './quizview.ts';
import type { QuizResultEvents, QuizResultState } from './QuizResultScreen.state.ts';
import type { WatchPickEvents } from './WatchPickScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type PracticeRunDeps = {
	content: Content;
	numbers: Numbers;
	store: Store;
	clock: Clock;
	rng: Rng;
	online: () => boolean;
	nav: { practice(replace?: boolean): void };
	checker: SignCheckerFactory;
};
export type PracticeRunView =
	| (Extract<QuizView, { screen: 'watch-pick' }> & { events: WatchPickEvents })
	| (Extract<QuizView, { screen: 'match' }> & { events: MatchEvents })
	| Exclude<CameraView, { screen: 'item-not-passed' }>
	| { screen: 'end'; state: QuizResultState; events: QuizResultEvents }
	| { screen: 'empty' }
	| { screen: 'store-failed' }
	| { screen: 'loading' };
export type PracticeRunHolder = { readonly view: PracticeRunView; start(): Promise<void>; stop(): void };

const KINDS: readonly string[] = ['mistakes', 'shuffle', 'lesson'] satisfies PracticeKind[];

/** `kind` and `lessonId` come from the address: an unknown kind, or a lesson that is locked or unknown, goes back to
 * Practice and writes nothing. */
export function createPracticeRunHolder(d: PracticeRunDeps, kind: PracticeKind, lessonId?: LessonId): PracticeRunHolder {
	const n = d.numbers;
	let failed = $state(false);
	let empty = $state(false);
	let run = $state.raw<{ plan: Plan; state: RunState }>();
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let end = $state.raw<{ cleared: number; left: number }>();
	let before: readonly SignId[] = []; // "Review my mistakes" when the set began
	let inLessons: readonly SignId[] = [];
	// A stored note is outside input: one whose sign is in no lesson takes no place in the mistakes.
	const knownNotes = async () => (await d.store.notes.all()).filter((x) => inLessons.includes(x.sign));
	let busy = false; // one event at a time: a second tap while a note saves is dropped
	let camTick = $state(0);
	let stopped = false;

	const setEnd = async () => {
		const after = mistakeSet(await knownNotes(), n);
		end = { cleared: before.filter((s) => !after.includes(s)).length, left: after.length };
	};
	function beginCamera(plan: Plan, state: RunState) {
		const s = plan.steps[state.index];
		if (!stopped && state.phase === 'camera' && s?.kind === 'camera') cameraRun.begin([...s.signs]);
	}
	// The note and the end are read before the run moves, so a failed store call leaves the item where it was.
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
		const note = outcomeNote(o);
		if (note && 'sign' in o) await noteCameraSign(d.store, o.sign, note, d.clock());
		// Read only now: a Skip tapped while the note was being saved has moved the run on, and it stands (FR-45).
		const { plan } = run;
		const state = afterOutcome(plan, run.state, o, d.clock());
		// Any outcome can find the set done: a skip of the last item, or a late miss the end must count.
		if (state.phase === 'done') await setEnd();
		if (stopped) return;
		run = { plan, state }; // nothing is saved: a set is never saved and never writes a best row (F-187)
		if (o.t === 'item-over') beginCamera(plan, state);
	}
	const cameraRun = createCameraRun({ checker: d.checker, numbers: n, clock: d.clock, activity: 'practice', onOutcome });
	cameraRun.onChange(() => (camTick += 1));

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
		const best = await d.store.best.all();
		const { lessons, unlocked } = practiceInput(d.content, best, n);
		if (!KINDS.includes(kind) || (kind === 'lesson' && !practiceLessons({ lessons, unlocked, best }).some((l) => l.id === lessonId))) return d.nav.practice(true);
		inLessons = [...lessons.values()].flat();
		const notes = await knownNotes();
		before = mistakeSet(notes, n);
		const signs = practiceSigns({ kind, lesson: lessonId, lessons, unlocked, notes, n, rng: d.rng });
		const plan = buildPlan({ activity: 'practice', id: kind, c: d.content, n, camera: cameraSigns(d.content, buildKind()), rng: d.rng, signs });
		if (plan.steps.length === 0) empty = true;
		else run = { plan, state: startRun(plan, d.clock()) };
	}

	function step(f: (r: { plan: Plan; state: RunState }) => Promise<void>): void {
		if (busy || !run || end) return;
		busy = true;
		void f(run).finally(() => (busy = false));
	}

	async function answered(plan: Plan, a: Answered) {
		await noteSigns(d.store, a.notes, d.clock());
		board = a.board;
		run = { plan, state: a.after };
	}

	// next on the last question ends the set: settleQuiz is how the engine says it was the last one.
	const next = () =>
		step(async ({ plan, state }) => {
			const now = d.clock();
			const settled = settleQuiz(plan, state, undefined, n, now);
			if (settled === state) return void (run = { plan, state: advance(plan, state, { t: 'next' }, now) });
			if (cameraAfterQuiz(plan, settled)) {
				run = { plan, state: advance(plan, settled, { t: 'next' }, now) };
				return beginCamera(plan, run.state);
			}
			await setEnd();
			run = { plan, state: settled };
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

	const stop = () => {
		stopped = true;
		cameraRun.stop();
	};

	function view(): PracticeRunView {
		void camTick;
		if (failed) return { screen: 'store-failed' };
		if (empty) return { screen: 'empty' };
		if (!run) return { screen: 'loading' };
		const { plan, state } = run;
		const l = lang();
		const back = () => d.nav.practice(true); // a set is never resumed, so it leaves no history entry
		const header: Header = {
			title: kind === 'mistakes' ? 's31b.review' : kind === 'shuffle' ? 's36.shuffle' : { typed: d.content.lessons.get(lessonId ?? '')?.name[l] ?? '' },
			run: 'practice',
			noCamera: plan.steps.some((s) => s.kind === 'camera') ? undefined : true,
			offline: !d.online(),
			backup: 'on-phone'
		};
		if (cameraRun.screen) {
			const onClose = () => {
				cameraRun.stop();
				back();
			};
			const cam = cameraView({ run: cameraRun, c: d.content, plan, state, header: { ...header, cameraOff: !cameraRun.cameraOn }, l, n, onClose });
			if (cam && cam.screen !== 'item-not-passed') return cam;
		}
		if (end) {
			const r = runResult(plan, state, n);
			const none = () => {}; // Try again, Watch again and Go are not drawn at a practice end
			return {
				screen: 'end',
				// need is not drawn at a practice end: practice has no pass mark (FR-69).
				state: { header, right: r.correct, total: r.total, need: 0, practice: end },
				events: { onClose: back, onPracticeList: back, onRetry: none, onReview: none, onGo: none }
			};
		}
		const q = quizView({ c: d.content, plan, state, board, header, l });
		if (!q) return { screen: 'loading' };
		return q.screen === 'watch-pick'
			? { ...q, events: { onClose: back, onPick: pick, onNext: next } }
			: { ...q, events: { onClose: back, onPick: pair, onNext: next } };
	}

	return {
		get view() {
			return view();
		},
		start,
		stop
	};
}
