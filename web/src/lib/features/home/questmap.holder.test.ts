import 'fake-indexeddb/auto';
import { afterEach, expect, it, vi } from 'vitest';
import { oneSignCameraList } from '#lib/core/testkit.ts';
import { cardStops } from '#lib/core/unlock.ts';
import { loadContent } from '#lib/data/content.ts';
import { paused, setPaused } from '#lib/data/motion.svelte.ts';
import { store } from '#lib/data/store.ts';
import { setLang, t } from '#lib/data/text.svelte.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { createQuestMapHolder, type QuestMapDeps } from './questmap.holder.svelte.ts';

// The quest map holder (S2-21; F-010, F-021; FR-24, FR-25) over the stand-in content of S2-18 and a store in memory.
const content = loadContent('dev');
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' };
const alphabetLessons = cardStops(content, 'alphabet').filter((s) => s.kind === 'lesson').map((s) => s.id);
const deps = () => ({ content, numbers, store: createStore(), online: () => true, nav: { home: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn(), tab: vi.fn(), signCheck: vi.fn() } }) satisfies QuestMapDeps;

async function loaded(d = deps(), card: Parameters<typeof createQuestMapHolder>[1] = 'alphabet') {
	const h = createQuestMapHolder(d, card);
	await h.load();
	return h;
}

afterEach(() => setLang('en'));

it("a stop's kind comes from the content, not from its name (F-021)", async () => {
	const stops = (await loaded()).state!.stops;
	expect(stops.map((s) => [s.id, s.kind])).toEqual(cardStops(content, 'alphabet').map((s) => [s.id, s.kind]));
	expect(stops.filter((s) => s.kind === 'challenge').length).toBeGreaterThan(0);
	expect(stops.at(-1)?.kind).toBe('final');
});

it('a locked stop says what opens it, with the name of the stop before it', async () => {
	const stops = (await loaded()).state!.stops;
	expect(stops[1]).toMatchObject({ status: 'locked', opens: t('s10.opens.after', { name: stops[0].name }) });
	const challenge = stops.findIndex((s) => s.kind === 'challenge');
	expect(stops[challenge + 1].opens).toBe(t('s10.opens.after', { name: stops[challenge].name }));
	expect(stops[challenge].name).toMatch(/^Challenge · /);
});

it('a stop is locked until the stop before it is completed (FR-25)', async () => {
	const d = deps();
	await d.store.best.save(alphabetLessons[0], { ...done, completed: false, quizPassed: false });
	const before = (await loaded(d)).state!;
	expect(before.stops.slice(0, 2).map((s) => s.status)).toEqual(['in-progress', 'locked']);
	await d.store.best.save(alphabetLessons[0], done);
	const after = (await loaded(d)).state!;
	expect(after.stops.slice(0, 3).map((s) => s.status)).toEqual(['mastered', 'not-started', 'locked']); // no camera sign in S2, so a passed lesson is Mastered
	expect(after.stops[1].next).toBe(true);
	expect(after.next?.id).toBe(alphabetLessons[1]);
	(await loaded(d)).events.onOpenStop(after.stops[2].id);
	expect(d.nav.lesson).not.toHaveBeenCalled();
});

it('an open Challenge and an open Final Quest open at their own addresses (S2-23)', async () => {
	const nav = { home: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn(), tab: vi.fn(), signCheck: vi.fn() };
	const d = { ...deps(), nav };
	for (const s of cardStops(content, 'alphabet').filter((x) => x.kind !== 'final')) await d.store.best.save(s.id, done);
	const h = await loaded(d);
	h.events.onOpenStop('challenge-alphabet-1');
	h.events.onOpenStop('final-alphabet');
	expect(nav.challenge).toHaveBeenCalledExactlyOnceWith('challenge-alphabet-1');
	expect(nav.finalQuest).toHaveBeenCalledExactlyOnceWith('final-alphabet');
});

it('Pause motion stores the choice', async () => {
	setPaused(false);
	const h = await loaded();
	h.events.onTogglePause?.();
	expect(paused()).toBe(true);
	expect(h.state!.paused).toBe(true);
	await vi.waitFor(async () => expect((await store.settings.get())?.paused).toBe(true));
});

// Sign Check later (S3-14b; FR-134, F-198): the stand-in content with sign-a, a sign of Lesson 1, on the camera list.
const withCamera = () => ({ ...deps(), content: { ...content, camera: oneSignCameraList('sign-a') } });

it('questmap: FR-134 a lesson with a passed quiz and no Sign Check carries signCheck true', async () => {
	const d = withCamera();
	await d.store.best.save(alphabetLessons[0], done);
	const stops = (await loaded(d)).state!.stops;
	expect(stops[0]).toMatchObject({ id: alphabetLessons[0], status: 'completed', signCheck: true });
	expect(stops.filter((s) => s.signCheck).length).toBe(1);
});

it('questmap: a lesson with Sign Check passed, no quiz pass or no camera sign carries no signCheck', async () => {
	const d = withCamera();
	await d.store.best.save(alphabetLessons[0], { ...done, signCheckPassed: true });
	expect((await loaded(d)).state!.stops[0].signCheck).toBeUndefined();
	const d2 = withCamera();
	await d2.store.best.save(alphabetLessons[0], { ...done, completed: false, quizPassed: false });
	expect((await loaded(d2)).state!.stops[0].signCheck).toBeUndefined();
	const d3 = deps(); // no sign of this build on the camera list
	await d3.store.best.save(alphabetLessons[0], done);
	expect((await loaded(d3)).state!.stops[0].signCheck).toBeUndefined();
});

it('questmap: onSignCheckLater opens the Sign Check later route of that lesson', async () => {
	const d = withCamera();
	await d.store.best.save(alphabetLessons[0], done);
	(await loaded(d)).events.onSignCheckLater(alphabetLessons[0]);
	expect(d.nav.signCheck).toHaveBeenCalledExactlyOnceWith(alphabetLessons[0]);
});
