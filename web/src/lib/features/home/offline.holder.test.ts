import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import type { Best } from '#lib/core/rules/merge.ts';
import { CARDS, cardStops } from '#lib/core/unlock.ts';
import { loadContent } from '#lib/data/content.ts';
import { numbers } from '#lib/data/rules.ts';
import { createStore } from '#lib/data/store.ts';
import { createOfflineHolder } from './offline.holder.svelte.ts';
import { createQuestMapHolder, type QuestMapDeps } from './questmap.holder.svelte.ts';

// The offline holder (S2-29b; F-050, FR-120, FR-125): until the worker says every file is saved, a stop other than
// Lesson 1 (whose files come with the site) needs internet once while the device is offline, and the map says so.
const content = loadContent('dev');
const done: Best = { quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' };
const allStops = CARDS.flatMap((card) => cardStops(content, card).map((s) => s.id));
const [lesson1, lesson2] = cardStops(content, 'alphabet').map((s) => s.id);

class FakeWorkers extends EventTarget {
	controller = { postMessage: vi.fn() };
	say(data: unknown) {
		this.dispatchEvent(Object.assign(new Event('message'), { data, source: this.controller }));
	}
}
let workers: FakeWorkers;
beforeEach(() => {
	workers = new FakeWorkers();
	vi.stubGlobal('navigator', { serviceWorker: workers });
});
afterEach(() => vi.unstubAllGlobals());
const notFinished = { type: 'offline-progress', done: 1, total: 3, stopped: false };

it('with the network off and the download not finished, every stop except Lesson 1 needs internet once', () => {
	const h = createOfflineHolder({ content, online: () => false });
	h.start();
	workers.say(notFinished);
	expect(allStops.filter((id) => h.needsInternet(id))).toEqual(allStops.filter((id) => id !== lesson1));
	// Every file saved: nothing needs internet, even offline.
	workers.say({ type: 'offline-progress', done: 3, total: 3, stopped: false });
	expect(allStops.filter((id) => h.needsInternet(id))).toEqual([]);
});

it('tapping such a stop opens the needs-internet sheet and does not leave the map', async () => {
	const store = createStore();
	await store.best.save(lesson1, done);
	const d = { content, numbers, store, online: () => false, nav: { home: vi.fn(), lesson: vi.fn(), challenge: vi.fn(), finalQuest: vi.fn(), tab: vi.fn(), signCheck: vi.fn() } } satisfies QuestMapDeps;
	const h = createQuestMapHolder(d, 'alphabet');
	h.start();
	await h.load();
	workers.say(notFinished);
	expect(h.state!.stops.find((s) => s.id === lesson2)).toMatchObject({ status: 'not-started', needsInternet: true });
	expect(h.state!.stops.find((s) => s.id === lesson1)?.needsInternet).toBeUndefined();
	expect(h.offline.sheet).toBeNull();
	h.events.onOpenStop(lesson2);
	expect(d.nav.lesson).not.toHaveBeenCalled();
	expect(h.offline.sheet).toEqual({ what: 'lesson' });
	h.offline.events.onOk();
	h.events.onSignCheckLater(lesson2); // S3-14b: "Do Sign Check" for a stop not yet on this device opens the same sheet
	expect(d.nav.signCheck).not.toHaveBeenCalled();
	expect(h.offline.sheet).toEqual({ what: 'lesson' });
	h.offline.events.onOk();
	expect(h.offline.sheet).toBeNull();
	h.events.onOpenStop(lesson1);
	expect(d.nav.lesson).toHaveBeenCalledWith(lesson1);
});

it('online, no stop needs internet', () => {
	const h = createOfflineHolder({ content, online: () => true });
	h.start();
	workers.say(notFinished);
	expect(allStops.filter((id) => h.needsInternet(id))).toEqual([]);
});
