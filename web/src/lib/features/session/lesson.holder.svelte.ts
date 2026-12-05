// The lesson state holder (S2-10; F-010, F-187, F-188; NFR-40): it plays a lesson's saved run with core's engine, saves
// the run after every step and gives the screen to draw, with ready words and its events. The rules stay in core.
import type { Clock, Rng } from '#lib/core/clock.ts';
import { cameraSigns, type Content, type Sign } from '#lib/core/content.ts';
import { buildPlan, type Plan, type Step } from '#lib/core/engine/plan.ts';
import type { RunState, SavedRun } from '#lib/core/engine/state.ts';
import { advance, bestOf, resumeRun, runResult, settleQuiz, startRun } from '#lib/core/engine/step.ts';
import type { LessonId, SignId } from '#lib/core/ids.ts';
import { applyNote } from '#lib/core/notes.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { gateOpen } from '#lib/core/rules/quizGate.ts';
import { findLesson, findSign, howTo, meaning } from '#lib/data/content.ts';
import { paused, setPaused } from '#lib/data/motion.svelte.ts';
import type { Store } from '#lib/data/store.ts';
import { LANGS, lang, t, type TextKey } from '#lib/data/text.svelte.ts';
import type { LearnEvents, LearnState } from './LearnScreen.state.ts';
import type { LessonIntroEvents, LessonIntroState } from './LessonIntroScreen.state.ts';
import type { LessonSummaryEvents, LessonSummaryState } from './LessonSummaryScreen.state.ts';
import { lessonHeader } from './main.ts';
import type { MatchEvents, MatchState } from './MatchScreen.state.ts';
import type { QuizResultEvents, QuizResultState } from './QuizResultScreen.state.ts';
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
};
export type LessonView =
	| { screen: 'intro'; state: LessonIntroState; events: LessonIntroEvents }
	| { screen: 'learn'; state: LearnState; events: LearnEvents }
	| { screen: 'watch-pick'; state: WatchPickState; events: WatchPickEvents }
	| { screen: 'match'; state: MatchState; events: MatchEvents }
	| { screen: 'quiz-result'; state: QuizResultState; events: QuizResultEvents }
	| { screen: 'summary'; state: LessonSummaryState; events: LessonSummaryEvents }
	| { screen: 'missing' }
	| { screen: 'loading' };
export type LessonHolder = { readonly view: LessonView; start(): Promise<void> };

/** What the step on screen shows that the run does not keep: the option picked, and the Match board's pairs. */
type Board = { step: number; picked?: number; chosen?: SignId; pairs: readonly { sign: SignId; meaning: SignId }[] };

const isQuiz = (s: Plan['steps'][number]) => s.kind === 'watch-pick' || s.kind === 'match';
/** Two steps alike but for a question's signs: the same kind, the same sign card, as many options. */
const sameShape = (a: Step, b: Step) =>
	a.kind === b.kind && (a.kind !== 'sign' || (b.kind === 'sign' && a.sign === b.sign)) && (!('options' in a) || ('options' in b && a.options.length === b.options.length));
const signsOf = (p: Plan) => p.steps.flatMap((s) => (s.kind === 'note' ? [] : s.kind === 'sign' ? [s.sign] : s.kind === 'camera' ? s.signs : s.options));

export function createLessonHolder(d: LessonDeps, id: LessonId): LessonHolder {
	const n = d.numbers;
	let missing = $state(false);
	let run = $state.raw<SavedRun>();
	let best = $state.raw<Best>(); // the merged best, from the quiz result on
	let board = $state.raw<Board>({ step: -1, pairs: [] });
	let resumed = $state(false);
	let half = $state(false);
	let busy = false; // one event at a time: a second tap while a step saves is dropped

	async function start() {
		if (!findLesson(d.content, id)) {
			missing = true; // an address anyone can type: no row is written for it
			return;
		}
		const row = await d.store.run.get(id);
		const now = d.clock();
		const plan = buildPlan({ activity: 'lesson', id, c: d.content, n, camera: cameraSigns(d.content, 'dev'), rng: d.rng });
		// A stored row is outside input: it is used only when its plan has this lesson's shape (only the questions may
		// differ), names signs the content has, and a result or summary holds its result. Else the lesson starts again.
		const { phase, result, index } = row?.state ?? {};
		const usable =
			row &&
			row.plan.id === id &&
			row.plan.activity === 'lesson' &&
			row.plan.gateAfter === plan.gateAfter &&
			row.plan.steps.length === plan.steps.length &&
			row.plan.steps.every((s, i) => sameShape(s, plan.steps[i])) &&
			signsOf(row.plan).every((s) => findSign(d.content, s)) &&
			(phase === 'done' ? result?.passed && index === plan.steps.length : phase !== 'result' || result);
		if (!usable) {
			run = { plan, state: startRun(plan, now) };
			return;
		}
		// At its result or summary the run was saved; its best may not have been (F-188). The merge is repeat-safe, so it is
		// saved again. A retry that kept an earlier result is not settled yet, so it writes nothing.
		if (phase === 'result' || phase === 'done') best = await d.store.best.save(id, bestOf(row.plan, row.state, n));
		if (row.state.phase === 'done') run = row; // shown again as its summary, never resumed as a lesson
		else {
			run = { plan: row.plan, state: resumeRun(row.plan, row.state, now) };
			resumed = true;
		}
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

	async function note(sign: SignId, right: boolean) {
		const old = (await d.store.notes.all()).find((x) => x.sign === sign);
		const next = applyNote(old, sign, right ? 'right' : 'missed', d.clock());
		if (next) await d.store.notes.save(next);
	}

	// next settles the quiz first; at the result the run is saved, holding what it added, and then the best (F-188).
	const next = () =>
		step(async ({ plan, state }) => {
			const now = d.clock();
			const settled = settleQuiz(plan, state, await d.store.best.get(id), n, now);
			if (settled === state) return save(plan, advance(plan, state, { t: 'next' }, now));
			await save(plan, settled);
			best = await d.store.best.save(id, bestOf(plan, settled, n));
		});
	const back = () => step(({ plan, state }) => save(plan, advance(plan, state, { t: 'back' }, d.clock())));

	const pick = (index: number) =>
		step(async ({ plan, state }) => {
			const q = plan.steps[state.index];
			if (q?.kind !== 'watch-pick' || state.answers.some((a) => a.step === state.index) || q.options[index] === undefined) return;
			const right = q.options[index] === q.sign;
			const after = advance(plan, state, { t: 'answer', right }, d.clock());
			await note(q.sign, right);
			await save(plan, after, { step: state.index, picked: index, pairs: [] });
		});

	const pair = (side: 'sign' | 'meaning', index: number) =>
		step(async ({ plan, state }) => {
			const q = plan.steps[state.index];
			if (q?.kind !== 'match' || state.answers.some((a) => a.step === state.index)) return;
			const b: Board = board.step === state.index ? board : { step: state.index, pairs: [] };
			const id = side === 'sign' ? q.options[index] : [...q.options].sort()[index];
			if (id === undefined || b.pairs.some((p) => p[side] === id)) return; // a pair is final
			if (side === 'sign') return void (board = { ...b, chosen: id });
			if (b.chosen === undefined) return;
			const done: Board = { step: state.index, pairs: [...b.pairs, { sign: b.chosen, meaning: id }] };
			if (done.pairs.length < q.options.length) return void (board = done);
			// The board settles once (D5c). The engine counts a board right when every pair was right the first time, so
			// it hears each pair that missed, then every pair as matched.
			const misses = done.pairs.filter((p) => p.sign !== p.meaning).length;
			const now = d.clock();
			let after = state;
			for (const right of [...Array<boolean>(misses).fill(false), ...q.options.map(() => true)]) after = advance(plan, after, { t: 'answer', right }, now);
			for (const p of done.pairs) await note(p.sign, p.sign === p.meaning);
			await save(plan, after, done);
		});

	const close = () => d.nav.home();

	function view(): LessonView {
		if (missing) return { screen: 'missing' };
		const lesson = findLesson(d.content, id);
		if (!run || !lesson) return { screen: 'loading' };
		const { plan, state } = run;
		const l = lang();
		const sign = (s: SignId) => findSign(d.content, s) as Sign; // the row was checked against the content at start
		const label = (s: SignId) => meaning(sign(s), l);
		const at = plan.steps[state.index];
		const header = (part: 0 | 1) =>
			lessonHeader({ name: lesson.name[l], part, noCamera: !plan.steps.some((s) => s.kind === 'camera'), offline: !d.online() });
		// A quiz picture is a still letter's photo or another sign's video; a draft sign without one shows a stand-in.
		const picture = (s: Sign, other: string) => {
			const photo = s.kind === 'still-letter';
			const has = photo ? s.media?.photo : s.media?.video;
			return { photo, box: s.draft && !has ? t('s13.standin', { sign: meaning(s, l) }) : other };
		};
		const result = state.result;

		if (state.phase === 'done' && result) {
			const r = runResult(plan, state, n);
			const topic = d.content.topics.get(lesson.topic);
			const place = topic?.lessons.indexOf(id) ?? -1;
			const after = topic && findLesson(d.content, topic.lessons[place + 1] ?? '');
			return {
				screen: 'summary',
				state: {
					header: header(1),
					lesson: place + 1,
					again: result.again,
					mastered: r.status === 'mastered',
					stars: (best?.stars ?? result.stars) as 1 | 2 | 3,
					...(result.pointsAdded > 0 ? { points: result.pointsAdded } : {}),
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
					onSeeBadge: () => {} // S2-23
				}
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
			return {
				screen: 'learn',
				state: {
					header: header(0),
					count,
					sign: {
						id: s.id,
						word: meaning(s, l),
						others: LANGS.filter((x) => x !== l).map((x) => meaning(s, x)) as [string, string],
						...picture(s, t('s13.media', { n: count.n })),
						also: s.also?.[l],
						howTo: howTo(s, l),
						mistake: s.mistake[l],
						tip: s.tip?.[l],
						video: s.media?.video
					},
					half,
					resumed
				},
				events: { onClose: close, onNext: next, onBack: back, onHalf: () => (half = !half), onPause: () => setPaused(!paused()), onTryAgain: () => {} }
			};
		}
		if (at?.kind !== 'watch-pick' && at?.kind !== 'match') return { screen: 'loading' }; // a camera step: S2-14 adds its view
		const quiz = plan.steps.filter(isQuiz);
		const count = { n: quiz.indexOf(at) + 1, total: quiz.length };
		const answer = state.answers.find((a) => a.step === state.index);
		const b = board.step === state.index ? board : undefined;
		if (at.kind === 'watch-pick') {
			const right = at.options.indexOf(at.sign);
			const mark = (i: number) => (!answer ? undefined : i === right ? (answer.right ? ('right' as const) : ('answer' as const)) : i === b?.picked ? ('miss' as const) : undefined);
			return {
				screen: 'watch-pick',
				state: {
					header: header(1),
					count,
					...picture(sign(at.sign), t('s13.media', { n: count.n })),
					options: at.options.map((o, i) => ({ id: o, label: label(o), mark: mark(i) })),
					result: answer && { right: answer.right, answer: label(at.sign) }
				},
				events: { onClose: close, onPick: pick, onNext: next }
			};
		}
		// shortcut: a board reopened after a reload has lost its pairs and shows every item as the board's answer; keep the
		// pairs in the run if the pilot shows it matters.
		const markOf = (s: SignId, side: 'sign' | 'meaning') => {
			const p = b?.pairs.find((x) => x[side] === s);
			return p ? (p.sign === p.meaning ? ('right' as const) : ('miss' as const)) : answer && (answer.right ? ('right' as const) : ('miss' as const));
		};
		const item = (s: SignId, side: 'sign' | 'meaning', text: string) => {
			const mark = markOf(s, side);
			return { id: s, label: text, mark, chosen: side === 'sign' && !mark && b?.chosen === s ? true : undefined };
		};
		return {
			screen: 'match',
			state: {
				header: header(1),
				count,
				// shortcut: numbers.json matchPairs is 3 and the text has match.s1 to match.s3; add keys if it grows.
				signs: at.options.map((s, i) => ({ ...item(s, 'sign', picture(sign(s), t(`match.s${i + 1}` as TextKey)).box), photo: sign(s).kind === 'still-letter' })),
				meanings: [...at.options].sort().map((s) => item(s, 'meaning', label(s)))
			},
			events: { onClose: close, onPick: pair, onNext: next }
		};
	}

	return {
		get view() {
			return view();
		},
		start
	};
}
