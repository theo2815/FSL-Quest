// What the lesson, Challenge and Final Quest holders share (S2-23; F-022, F-187): a quiz step's screen, its answers, the
// check of a stored run, and the badges a result earns. The rules stay in core; the run state stays in each holder.
import { earnedBadges, type StopInfo } from '#lib/core/badges.ts';
import type { Content, Sign } from '#lib/core/content.ts';
import type { Plan, Step } from '#lib/core/engine/plan.ts';
import type { RunState, SavedRun } from '#lib/core/engine/state.ts';
import { advance, cameraItemPassed } from '#lib/core/engine/step.ts';
import type { BadgeId, CardId, LangCode, SignId } from '#lib/core/ids.ts';
import { applyNote } from '#lib/core/notes.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { CARDS } from '#lib/core/unlock.ts';
import { findSign, meaning } from '#lib/data/content.ts';
import type { Store } from '#lib/data/store.ts';
import { t, type TextKey } from '#lib/data/text.svelte.ts';
import type { Count, Header } from './main.ts';
import type { MatchState } from './MatchScreen.state.ts';
import type { WatchPickState } from './WatchPickScreen.state.ts';

/** What the step on screen shows that the run does not keep: the option picked, and the Match board's pairs. */
export type Board = { step: number; picked?: number; chosen?: SignId; pairs: readonly { sign: SignId; meaning: SignId }[] };

const isQuiz = (s: Step) => s.kind === 'watch-pick' || s.kind === 'match';
/** Two steps alike but for a question's signs: the same kind, the same sign card, as many options or camera signs. */
const sameShape = (a: Step, b: Step) =>
	a.kind === b.kind &&
	(a.kind !== 'sign' || (b.kind === 'sign' && a.sign === b.sign)) &&
	(a.kind !== 'camera' || (b.kind === 'camera' && a.signs.length === b.signs.length)) &&
	(!('options' in a) || ('options' in b && a.options.length === b.options.length));
const signsOf = (p: Plan) => p.steps.flatMap((s) => (s.kind === 'note' ? [] : s.kind === 'sign' ? [s.sign] : s.kind === 'camera' ? s.signs : [s.sign, ...s.options]));

/** A stored row is outside input: it is used only when its plan has the shape of the plan built now (only the questions
 * may differ) and names signs the content has. */
export const sameRun = (row: SavedRun | undefined, plan: Plan, c: Content): row is SavedRun =>
	!!row &&
	row.state?.v === 1 &&
	row.plan.id === plan.id &&
	row.plan.activity === plan.activity &&
	row.plan.gateAfter === plan.gateAfter &&
	row.plan.steps.length === plan.steps.length &&
	row.plan.steps.every((s, i) => sameShape(s, plan.steps[i])) &&
	signsOf(row.plan).every((s) => findSign(c, s));

/** A sign's picture: a photo when it has no video and is a still letter or has a photo; a draft sign without media shows a stand-in. */
export function picture(s: Sign, other: string, l: LangCode, mode: 'learn' | 'quiz' = 'quiz') {
	const hasVideo = !!s.media?.video;
	const chosenPhoto = mode === 'learn' ? s.media?.photo : (s.media?.quizPhoto ?? s.media?.photo);
	const photo = !hasVideo && (s.kind === 'still-letter' || !!chosenPhoto);
	const has = photo ? chosenPhoto : s.media?.video;
	const photoSrc = photo ? chosenPhoto : undefined;
	return { photo, ...(photoSrc ? { photoSrc } : {}), box: s.draft && !has ? t('s13.standin', { sign: meaning(s, l) }) : other };
}

export type QuizView = { screen: 'watch-pick'; state: WatchPickState } | { screen: 'match'; state: MatchState };

/** The screen of the quiz step the run is on, or undefined when it is on another kind of step. */
export function quizView(a: { c: Content; plan: Plan; state: RunState; board: Board; header: Header; l: LangCode }): QuizView | undefined {
	const { plan, state, l } = a;
	const at = plan.steps[state.index];
	if (at?.kind !== 'watch-pick' && at?.kind !== 'match') return undefined;
	const sign = (s: SignId) => findSign(a.c, s) as Sign; // the row was checked against the content at start
	const label = (s: SignId) => meaning(sign(s), l);
	const quiz = plan.steps.filter(isQuiz);
	const count: Count = { n: quiz.indexOf(at) + 1, total: quiz.length };
	const answer = state.answers.find((x) => x.step === state.index);
	const b = a.board.step === state.index ? a.board : undefined;
	if (at.kind === 'watch-pick') {
		const right = at.options.indexOf(at.sign);
		const mark = (i: number) => (!answer ? undefined : i === right ? (answer.right ? ('right' as const) : ('answer' as const)) : i === b?.picked ? ('miss' as const) : undefined);
		return {
			screen: 'watch-pick',
			state: {
				header: a.header,
				count,
				...picture(sign(at.sign), t('s13.media', { n: count.n }), l, 'quiz'),
				options: at.options.map((o, i) => ({ id: o, label: label(o), mark: mark(i) })),
				result: answer && { right: answer.right, answer: label(at.sign) }
			}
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
			header: a.header,
			count,
			// shortcut: numbers.json matchPairs is 3 and the text has match.s1 to match.s3; add keys if it grows.
			signs: at.options.map((s, i) => {
				const pic = picture(sign(s), t(`match.s${i + 1}` as TextKey), l, 'quiz');
				return { ...item(s, 'sign', pic.box), photo: pic.photo, ...(pic.photoSrc ? { photoSrc: pic.photoSrc } : {}) };
			}),
			meanings: [...at.options].sort().map((s) => item(s, 'meaning', label(s)))
		}
	};
}

/** What one answer changes: the run state to save, the board to show, and each sign's right or missed. */
export type Answered = { after: RunState; board: Board; notes: readonly [SignId, boolean][] };

/** A pick on a Watch and Pick question; undefined when the step is not one, is answered, or the option does not exist. */
export function answerPick(plan: Plan, state: RunState, index: number, now: string): Answered | undefined {
	const q = plan.steps[state.index];
	if (q?.kind !== 'watch-pick' || state.answers.some((a) => a.step === state.index) || q.options[index] === undefined) return undefined;
	const right = q.options[index] === q.sign;
	return { after: advance(plan, state, { t: 'answer', right }, now), board: { step: state.index, picked: index, pairs: [] }, notes: [[q.sign, right]] };
}

/** A tap on a Match board: the board alone while pairs are left (no after), the answer once it is full. */
export function answerPair(plan: Plan, state: RunState, board: Board, side: 'sign' | 'meaning', index: number, now: string): { board: Board; done?: Answered } | undefined {
	const q = plan.steps[state.index];
	if (q?.kind !== 'match' || state.answers.some((a) => a.step === state.index)) return undefined;
	const b: Board = board.step === state.index ? board : { step: state.index, pairs: [] };
	const id = side === 'sign' ? q.options[index] : [...q.options].sort()[index];
	if (id === undefined || b.pairs.some((p) => p[side] === id)) return undefined; // a pair is final
	if (side === 'sign') return { board: { ...b, chosen: id } };
	if (b.chosen === undefined) return undefined;
	const full: Board = { step: state.index, pairs: [...b.pairs, { sign: b.chosen, meaning: id }] };
	if (full.pairs.length < q.options.length) return { board: full };
	// The board settles once (D5c). The engine counts a board right when every pair was right the first time, so it hears
	// each pair that missed, then every pair as matched.
	const misses = full.pairs.filter((p) => p.sign !== p.meaning).length;
	let after = state;
	for (const right of [...Array<boolean>(misses).fill(false), ...q.options.map(() => true)]) after = advance(plan, after, { t: 'answer', right }, now);
	return { board: full, done: { after, board: full, notes: full.pairs.map((p) => [p.sign, p.sign === p.meaning]) } };
}

/** FR-30, FR-34, FR-38: the camera items follow the quiz result at once, except a Challenge under its pass mark (F-193). */
export const cameraAfterQuiz = (plan: Plan, state: RunState): boolean =>
	state.phase === 'result' && plan.gateAfter !== undefined && plan.steps.length > plan.gateAfter + 1 && (plan.activity !== 'challenge' || state.result?.passed === true);

/** Each camera item of the run, in plan order (FR-35, FR-38). */
export const cameraItems = (plan: Plan, state: RunState): { signs: SignId[]; passed: boolean; skipped: boolean; notPassed: boolean }[] =>
	plan.steps.flatMap((x, i) => {
		if (x.kind !== 'camera') return [];
		const of = state.answers.filter((a) => a.step === i);
		return [{ signs: x.signs, passed: cameraItemPassed(plan, state, i), skipped: of.some((a) => !!a.skipped), notPassed: of.some((a) => !!a.notPassed) }];
	});

/** A sign's note after a right or missed answer (FR-67). */
export async function noteSigns(store: Store, notes: readonly [SignId, boolean][], at: string): Promise<void> {
	for (const [sign, right] of notes) {
		const old = (await store.notes.all()).find((x) => x.sign === sign);
		const next = applyNote(old, sign, right ? 'right' : 'missed', at);
		if (next) await store.notes.save(next);
	}
}

/** A sign's note after a camera answer (FR-58, FR-67): a pass on the first try, a later pass, or a miss. */
export async function noteCameraSign(store: Store, sign: SignId, outcome: 'first-try-pass' | 'missed' | 'right', at: string): Promise<void> {
	const old = (await store.notes.all()).find((x) => x.sign === sign);
	const next = applyNote(old, sign, outcome, at);
	if (next) await store.notes.save(next);
}

/**
 * FR-58, F-022: the badges the stored rows earn that are not stored yet, written once each. A best row's kind and its
 * camera signs come from the content and the camera list; a row whose ID the content no longer has is ignored.
 */
export async function awardBadges(d: { content: Content; numbers: Numbers; store: Store }, camera: ReadonlySet<SignId>, at: string): Promise<BadgeId[]> {
	const c = d.content;
	const best = await d.store.best.all();
	const info = new Map<string, StopInfo>();
	for (const l of c.lessons.values()) info.set(l.id, { kind: 'lesson', cameraSigns: l.signs.filter((s) => camera.has(s)).length });
	for (const tp of c.topics.values()) info.set(tp.challenge.id, { kind: 'challenge', cameraSigns: 0 });
	for (const k of c.cards.values()) info.set(k.finalQuest.id, { kind: 'final', cameraSigns: 0 });
	const finalsPassed = CARDS.filter((card): card is CardId => best.get(c.cards.get(card)?.finalQuest.id ?? '')?.completed === true);
	const had = new Set((await d.store.badges.all()).map((b) => b.id));
	const fresh = earnedBadges({ best, info, notes: await d.store.notes.all(), finalsPassed }, d.numbers).filter((id) => !had.has(id));
	for (const id of fresh) await d.store.badges.add(id, at);
	return fresh;
}

/** A badge's name and rule in the text language (progress.json and session.json hold badge.<id> and badge.<id>.rule). */
export const badgeWords = (id: BadgeId) => ({ name: t(`badge.${id}` as TextKey), rule: t(`badge.${id}.rule` as TextKey) });
