import { afterEach, expect, it, vi } from 'vitest';
import type { Clock } from '#lib/core/clock.ts';
import type { Content } from '#lib/core/content.ts';
import type { QuizItem } from '#lib/core/quizBuild.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { emptyCameraList, replayRng } from '#lib/core/testkit.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import { createFinalQuestHolder, type FinalQuestDeps, type FinalQuestHolder, type FinalQuestView } from './finalquest.holder.svelte.ts';

// The Final Quest state holder (S2-23; F-022, F-010, F-181; FR-31, FR-37, FR-38, FR-56, FR-58, FR-63, NFR-40) over the
// stand-in content, the real numbers, a store in memory, a fixed clock and a seeded Rng.
const FQ = 'final-alphabet'; // 26 signs: 20 items
const NOW = '2026-12-06T09:00:00.000Z';
const clock: Clock = () => NOW;
const content: Content = { ...loadContent('dev'), camera: [...emptyCameraList] };
const PASSED: Best = { quiz: 15, stars: 2, points: 150, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };

const tick = () => new Promise((r) => setTimeout(r, 0));
const tap = async (f: () => void) => {
	f();
	await tick();
};

function deps(over: Partial<FinalQuestDeps> = {}): FinalQuestDeps {
	const nav = { course: vi.fn(), certificate: vi.fn(), practiceRun: vi.fn() };
	return { content, numbers, store: createStore(), clock, rng: replayRng([0, 1, 2, 3]), online: () => true, nav, ...over };
}

async function started(d: FinalQuestDeps = deps(), id = FQ) {
	const h = createFinalQuestHolder(d, id);
	await h.start();
	return h;
}

function viewOf<S extends FinalQuestView['screen']>(h: FinalQuestHolder, screen: S): Extract<FinalQuestView, { screen: S }> {
	expect(h.view.screen).toBe(screen);
	return h.view as Extract<FinalQuestView, { screen: S }>;
}

/** Answers the item on screen, then Next. A wrong Match board pairs each sign with the next sign's meaning. */
async function answer(h: FinalQuestHolder, d: FinalQuestDeps, right: boolean, id: string) {
	const r = (await d.store.run.get(id))!;
	const it = r.plan.steps[r.state.index] as QuizItem;
	if (h.view.screen === 'watch-pick') {
		const i = h.view.state.options.findIndex((o) => (o.id === it.sign) === right);
		await tap(() => viewOf(h, 'watch-pick').events.onPick(i));
		return tap(viewOf(h, 'watch-pick').events.onNext);
	}
	const { signs, meanings } = viewOf(h, 'match').state;
	for (let s = 0; s < signs.length; s++) {
		await tap(() => viewOf(h, 'match').events.onPick('sign', s));
		const m = right ? signs[s].id : signs[(s + 1) % signs.length].id;
		await tap(() => viewOf(h, 'match').events.onPick('meaning', meanings.findIndex((x) => x.id === m)));
	}
	await tap(viewOf(h, 'match').events.onNext);
}

/** Start, then `right` items answered right and the rest wrong: the result shows. */
async function play(h: FinalQuestHolder, d: FinalQuestDeps, right: number, id = FQ) {
	const total = viewOf(h, 'start').state.items;
	await tap(viewOf(h, 'start').events.onStart);
	for (let i = 0; i < total; i++) await answer(h, d, i < right, id);
	return viewOf(h, 'result');
}

afterEach(() => setLang('en'));

it('final quest: FR-37 passes at 80% and not at 79%', async () => {
	const d = deps();
	const start = viewOf(await started(d), 'start').state;
	expect(start).toMatchObject({ card: 'course.alphabet', items: 20, pass: 16, guest: true, header: { run: 'final', noCamera: true } });
	expect((await play(await started(d), d, 16)).state).toMatchObject({ passed: true, items: { n: 16, total: 20 } });
	expect((await d.store.best.get(FQ))?.completed).toBe(true);
	const d2 = deps();
	const { state } = await play(await started(d2), d2, 15);
	expect(state).toMatchObject({ passed: false, items: { n: 15, total: 20 }, need: 16 });
	expect((await d2.store.best.get(FQ))?.completed).toBe(false);
});

it('final quest: FR-128 a Match board counts as one item', async () => {
	const d = deps();
	const h = await started(d);
	await tap(viewOf(h, 'start').events.onStart);
	const { plan } = (await d.store.run.get(FQ))!;
	const boards = plan.steps.filter((s) => s.kind === 'match').length;
	expect(boards).toBeGreaterThan(0);
	expect(plan.steps).toHaveLength(20);
	const v = h.view;
	if (v.screen !== 'watch-pick' && v.screen !== 'match') throw new Error(`no item on screen: ${v.screen}`);
	expect(v.state.count.total).toBe(20);
});

it('final quest: FR-58 the last Final Quest earns two badges and both are in the result', async () => {
	const d = deps();
	for (const id of ['final-alphabet', 'final-everyday', 'final-school']) await d.store.best.save(id, PASSED);
	await d.store.badges.add('alpha', '2026-12-01T09:00:00.000Z');
	const { state } = await play(await started(d, 'final-health'), d, 15, 'final-health');
	expect(state.passed).toBe(true);
	expect(state.badges?.map((b) => b.name)).toEqual(['Healthcare Helper', 'Quest Complete']);
	expect((await d.store.badges.all()).map((b) => b.id).sort()).toEqual(['alpha', 'health', 'quest']);
});

it('final quest: a guest result says the certificate needs an account', async () => {
	const nav = { course: vi.fn(), certificate: vi.fn(), practiceRun: vi.fn() };
	const d = deps({ nav });
	const { state, events } = await play(await started(d), d, 20);
	expect(state.guest).toBe(true);
	expect(state.badges?.map((b) => b.name)).toEqual(['Alphabet Master']);
	await tap(events.onCertificate);
	expect(nav.certificate).toHaveBeenCalledWith('alphabet');
});

it('final quest: the result adds points once and a replay adds none (FR-56)', async () => {
	const d = deps();
	const h = await started(d);
	expect((await play(h, d, 18)).state.points).toBe(180);
	await tap(viewOf(h, 'result').events.onTryAgain);
	const { state } = await play(h, d, 18);
	expect(state.points).toBeUndefined();
	expect(state.badges).toBeUndefined();
	expect((await d.store.best.get(FQ))?.points).toBe(180);
});

it('final quest: a stored run of an old version is dropped', async () => {
	const d = deps();
	const h1 = await started(d);
	await tap(viewOf(h1, 'start').events.onStart);
	for (let i = 0; i < 3; i++) await answer(h1, d, true, FQ);
	const row = (await d.store.run.get(FQ))!;
	// The store refuses to write such a row, so it comes back from the database as an older app version left it.
	const real = d.store;
	d.store = { ...real, run: { ...real.run, get: async (id) => (id === FQ ? { plan: row.plan, state: { ...row.state, v: 2 as 1 } } : real.run.get(id)) } };
	const h2 = await started(d);
	await tap(viewOf(h2, 'start').events.onStart);
	const v = h2.view;
	if (v.screen !== 'watch-pick' && v.screen !== 'match') throw new Error(`no item on screen: ${v.screen}`);
	expect(v.state.count.n).toBe(1);
	expect((await real.run.get(FQ))!.state.answers).toHaveLength(0); // the new run, saved over the old row
});
