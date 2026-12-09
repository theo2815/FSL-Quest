import { expect, it, vi } from 'vitest';
import type { Best } from '#lib/core/rules/merge.ts';
import { oneSignCameraList } from '#lib/core/testkit.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { createPracticeHolder, type PracticeDeps } from './practice.holder.svelte.ts';

// The Practice holder (S2-25; F-023, F-183; FR-66, FR-67) over the stand-in content, the real numbers and a store in
// memory.
const content = loadContent('dev');
const NOW = '2026-12-06T09:00:00.000Z';
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };

function deps(): PracticeDeps {
	return { content, numbers, store: createStore(), online: () => true, nav: { practiceRun: vi.fn(), tab: vi.fn(), signCheck: vi.fn() } };
}

async function loaded(d = deps()) {
	const h = createPracticeHolder(d);
	await h.load();
	return h;
}

it('the practice list holds every unlocked lesson, played or not, and no locked one (FR-66)', async () => {
	const d = deps();
	await d.store.best.save('lesson-alphabet-1', done);
	const s = (await loaded(d)).state!;
	expect(s.lessons.map((l) => [l.id, l.stars])).toEqual([
		['lesson-alphabet-1', 2],
		['lesson-alphabet-2', undefined]
	]);
	expect(s.lessons[0].name).toBe(content.lessons.get('lesson-alphabet-1')!.name.en);
	expect(s.someLocked).toBe(true);
});

it('a lesson never played shows no stars', async () => {
	const d = deps();
	await d.store.notes.save({ sign: 'no-such-sign', missed: true, missedAt: NOW, firstTryPass: false }); // a stored row the content lacks
	const s = (await loaded(d)).state!;
	expect(s.lessons).toEqual([{ id: 'lesson-alphabet-1', name: content.lessons.get('lesson-alphabet-1')!.name.en }]);
	expect(s.mistakes).toBe(0);
});

// Sign Check later (S3-14b; FR-134, F-198, F-199): the stand-in content with sign-a, a sign of Lesson 1, on the camera list.
const withCamera = (): PracticeDeps => ({ ...deps(), content: { ...content, camera: oneSignCameraList('sign-a') } });

it('practice: FR-134 the Sign Check later list holds a lesson with a passed quiz and no Sign Check', async () => {
	const d = withCamera();
	await d.store.best.save('lesson-alphabet-1', done);
	expect((await loaded(d)).state!.signCheck).toEqual([{ id: 'lesson-alphabet-1', name: content.lessons.get('lesson-alphabet-1')!.name.en }]);
});

it('practice: the list is empty when no lesson is offered', async () => {
	const d = withCamera();
	await d.store.best.save('lesson-alphabet-1', { ...done, signCheckPassed: true });
	expect((await loaded(d)).state!.signCheck).toEqual([]);
	expect((await loaded()).state!.signCheck).toEqual([]);
});

it('practice: onSignCheckLater opens the Sign Check later route of that lesson', async () => {
	const signCheck = vi.fn();
	const d = withCamera();
	(await loaded({ ...d, nav: { ...d.nav, signCheck } })).events.onSignCheckLater('lesson-alphabet-1');
	expect(signCheck).toHaveBeenCalledExactlyOnceWith('lesson-alphabet-1');
});
