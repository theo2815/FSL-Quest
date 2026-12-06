import { expect, it, vi } from 'vitest';
import { cameraSigns } from '#lib/core/content.ts';
import { percentOf, stopStatus } from '#lib/core/progress.ts';
import type { Best } from '#lib/core/rules/merge.ts';
import { cardStops } from '#lib/core/unlock.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { createProgressHolder, type ProgressDeps } from './progress.holder.svelte.ts';

// The Progress holder (S2-25; F-183; FR-56, FR-58, FR-65) over the stand-in content, the real numbers and a store in
// memory.
const content = loadContent('dev');
const NOW = '2026-12-06T09:00:00.000Z';
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };
const alphabet = cardStops(content, 'alphabet');

function deps() {
	const nav = { lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn(), course: vi.fn(), certificate: vi.fn(), tab: vi.fn() };
	return { content, numbers, store: createStore(), online: () => true, nav } satisfies ProgressDeps;
}

async function loaded(d = deps()) {
	const h = createProgressHolder(d);
	await h.load();
	return h;
}

it('progress: the percent of a card is stops completed over all its stops (FR-65): after Lesson 1 the Alphabet card, which has 9 stops, shows 11', async () => {
	const d = deps();
	expect(alphabet).toHaveLength(9);
	await d.store.best.save('lesson-alphabet-1', done);
	expect((await loaded(d)).state!.done!.courses[0]).toEqual({ id: 'alphabet', percent: 11, status: 'in-progress' });
});

it('progress: the numbers equal what the quest map shows for the same store', async () => {
	const d = deps();
	for (const s of alphabet.slice(0, 4)) await d.store.best.save(s.id, done);
	await d.store.badges.add('first', NOW);
	const s = (await loaded(d)).state!;
	const best = await d.store.best.all();
	const camera = cameraSigns(content, 'dev');
	// The quest map marks each stop with stopStatus; Progress's percent is the same stops counted.
	for (const c of s.done!.courses) expect(c.percent, c.id).toBe(percentOf(cardStops(content, c.id).map((x) => stopStatus(x.id, best, content, camera, numbers, new Set()))));
	const lessons = alphabet.slice(0, 4).filter((x) => x.kind === 'lesson').length;
	expect(s.done).toMatchObject({ stars: { n: 2 * lessons, total: 3 * content.lessons.size }, points: 40 * 4, badges: { n: 1, total: 6 } });
	expect(s.done!.badgeList.filter((b) => b.earned).map((b) => b.id)).toEqual(['first']);
});

it('progress: Completed means the Final Quest is passed (F-183)', async () => {
	const d = deps();
	for (const s of alphabet.slice(0, -1)) await d.store.best.save(s.id, done);
	expect((await loaded(d)).state!.done!.courses[0].status).toBe('in-progress');
	await d.store.best.save(alphabet.at(-1)!.id, done);
	expect((await loaded(d)).state!.done!.courses[0]).toEqual({ id: 'alphabet', percent: 100, status: 'completed' });
});

it('progress: with no result yet there is no done block (the empty state)', async () => {
	const s = (await loaded()).state!;
	expect(s.done).toBeUndefined();
	expect(s.next).toMatchObject({ id: 'lesson-alphabet-1', started: false });
});

it('progress: a completed card\'s certificate link calls Nav.certificate with the card', async () => {
	const d = deps();
	for (const s of alphabet) await d.store.best.save(s.id, done);
	const h = await loaded(d);
	expect(h.state!.done!.courses.find((c) => c.status === 'completed')?.id).toBe('alphabet');
	h.events.onCertificate('alphabet');
	expect(d.nav.certificate).toHaveBeenCalledWith('alphabet');
});
