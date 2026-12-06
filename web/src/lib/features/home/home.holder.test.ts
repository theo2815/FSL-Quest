import { afterEach, expect, it, vi } from 'vitest';
import { buildPlan } from '#lib/core/engine/plan.ts';
import { startRun } from '#lib/core/engine/step.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { replayRng } from '#lib/core/testkit.ts';
import { CARDS, cardStops } from '#lib/core/unlock.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore, type Store } from '#lib/data/store.ts';
import { setLang } from '#lib/data/text.svelte.ts';
import { createHomeHolder, type HomeDeps } from './home.holder.svelte.ts';
import { createQuestMapHolder, type QuestMapDeps } from './questmap.holder.svelte.ts';

// The Home holder (S2-21; F-010, F-067, F-183; FR-22, FR-23, FR-24) over the stand-in content of S2-18, the real
// numbers and a store in memory.
const content = loadContent('dev');
const NOW = '2026-12-06T09:00:00.000Z';
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };

function deps(store: Store = createStore(), online = () => true) {
	return { content, numbers, store, online, nav: { home: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn(), course: vi.fn(), tab: vi.fn() } } satisfies HomeDeps & QuestMapDeps;
}

/** A lesson run saved at its first step, as the lesson holder leaves it. */
async function saveRun(store: Store, id: string) {
	const plan = buildPlan({ activity: 'lesson', id, c: content, n: numbers, camera: new Set(), rng: replayRng([0]) });
	await store.run.save(id, { plan, state: startRun(plan, NOW) });
}

const alphabetLessons = cardStops(content, 'alphabet').filter((s) => s.kind === 'lesson').map((s) => s.id);

async function loaded(d = deps()) {
	const h = createHomeHolder(d);
	await h.load();
	return h;
}

afterEach(() => setLang('en'));

it('a fresh guest: Alphabet is open, the other three are locked, next step is Lesson 1 and not started', async () => {
	const s = (await loaded()).state!;
	expect(s.courses.map((c) => [c.id, c.status])).toEqual([
		['alphabet', 'not-started'],
		['everyday', 'locked'],
		['school', 'locked'],
		['health', 'locked']
	]);
	expect(s.next).toMatchObject({ id: 'lesson-alphabet-1', started: false });
	expect(s.next?.name).toBe(content.lessons.get('lesson-alphabet-1')!.name.en);
	expect(s.courses.find((c) => c.current)?.id).toBe('alphabet');
});

it('after Lesson 1 is completed the next step is Lesson 2', async () => {
	const d = deps();
	await d.store.best.save('lesson-alphabet-1', done);
	const s = (await loaded(d)).state!;
	expect(s.next?.id).toBe('lesson-alphabet-2');
	expect(s.courses[0].status).toBe('in-progress');
});

it('a stop that was started says continue (started is true)', async () => {
	const d = deps();
	await saveRun(d.store, 'lesson-alphabet-1');
	expect((await loaded(d)).state!.next).toMatchObject({ id: 'lesson-alphabet-1', started: true });
});

it('the other three cards open after every Alphabet lesson has 1 star (FR-23)', async () => {
	const d = deps();
	const one = { ...done, stars: 1 };
	for (const id of alphabetLessons.slice(0, 5)) await d.store.best.save(id, one);
	expect((await loaded(d)).state!.courses.slice(1).every((c) => c.status === 'locked')).toBe(true);
	await d.store.best.save(alphabetLessons[5], one);
	expect((await loaded(d)).state!.courses.slice(1).map((c) => c.status)).toEqual(['not-started', 'not-started', 'not-started']);
});

it('all four Final Quests passed: next is absent on Home, the map and Progress', async () => {
	// Progress has no holder until S2-25; it reads the same nextStep, which Home and the map prove here.
	const d = deps();
	for (const card of CARDS) for (const s of cardStops(content, card)) await d.store.best.save(s.id, done);
	const s = (await loaded(d)).state!;
	expect(s.next).toBeUndefined();
	expect(s.courses.every((c) => c.status === 'completed')).toBe(true);
	for (const card of CARDS) {
		const m = createQuestMapHolder(d, card);
		await m.load();
		expect(m.state?.next).toBeUndefined();
	}
});

it('first visit is true until a result exists', async () => {
	const d = deps();
	expect((await loaded(d)).state!.firstVisit).toBe(true);
	await d.store.best.save('lesson-alphabet-1', { ...done, completed: false, quizPassed: false, stars: 0 });
	expect((await loaded(d)).state!.firstVisit).toBe(false);
});

it('the offline chip follows online()', async () => {
	let on = true;
	const h = await loaded(deps(createStore(), () => on));
	expect(h.state!.offline).toBe(false);
	on = false;
	expect(h.state!.offline).toBe(true);
});

it("the Settings event of Home calls Nav.tab('settings')", async () => {
	const d = deps();
	const h = await loaded(d);
	h.events.onSettings();
	expect(d.nav.tab).toHaveBeenCalledExactlyOnceWith('settings');
	h.events.onNext();
	expect(d.nav.lesson).toHaveBeenCalledExactlyOnceWith('lesson-alphabet-1');
	h.events.onOpenCourse('alphabet');
	expect(d.nav.course).toHaveBeenCalledExactlyOnceWith('alphabet');
});
