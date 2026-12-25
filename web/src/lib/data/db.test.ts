import 'fake-indexeddb/auto';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Best } from '#lib/core/rules/merge.ts';
import type { SavedRun } from '#lib/core/engine/state.ts';
import { FslDb } from './db.ts';
import { createStore, openDb } from './store.ts';

// The device store (S2-06; data-model.md, the device part). Each test opens its own database name.
let n = 0;
const fresh = async () => {
	const db = new FslDb(`test-${++n}`);
	await db.open();
	return db;
};
const best = (b: Partial<Best> = {}): Best => ({
	quiz: 3,
	stars: 2,
	points: 20,
	completed: true,
	quizPassed: true,
	signCheckPassed: false,
	passedAt: '2026-12-05T01:00:00.000Z',
	...b
});
const run = (planId: string, savedAt: string, activity: 'lesson' | 'practice' = 'lesson'): SavedRun => ({
	plan: { id: planId, activity, steps: [{ kind: 'note' }, { kind: 'sign', sign: 'a' }], gateAfter: 1 },
	state: { v: 1, index: 1, phase: 'learn', answers: [{ step: 1, right: true }], tries: 0, matched: 0, savedAt }
});

describe('store', () => {
	afterEach(() => vi.restoreAllMocks());

	it('store: SR-13 settings saved are still there after the database is closed and opened again', async () => {
		const db = await fresh();
		await createStore(db).settings.save({ lang: 'fil', firstOpenDone: true });
		db.close();
		const again = new FslDb(db.name);
		await again.open();
		expect(await createStore(again).settings.get()).toEqual({ lang: 'fil', firstOpenDone: true });
	});

	it('store: the settings row holds browserWarned and it defaults to false', async () => {
		const db = await fresh();
		const s = createStore(db);
		// Absent until the warning was shown, and absent reads as false (data-model.md: boolean, default false).
		expect((await s.settings.get())?.browserWarned ?? false).toBe(false);
		await db.table('settings').put({ key: 'app', browserWarned: 'yes' }); // edited in the browser's tools: not a boolean
		expect((await createStore(db).settings.get())?.browserWarned ?? false).toBe(false);
		await createStore(db).settings.save({ browserWarned: true });
		expect(await createStore(db).settings.get()).toEqual({ browserWarned: true });
	});

	it('store: best saves the merge, so a worse replay keeps the higher stars', async () => {
		const s = createStore(await fresh());
		await s.best.save('l1', best({ stars: 3, quiz: 4 }));
		const after = await s.best.save('l1', best({ stars: 1, quiz: 2, passedAt: '2026-12-06T00:00:00.000Z' }));
		expect(after).toEqual(best({ stars: 3, quiz: 4 }));
		expect(await s.best.get('l1')).toEqual(after);
	});

	it('store: saving the same best result twice changes nothing', async () => {
		const db = await fresh();
		let tick = 0;
		const s = createStore(db, () => `2026-12-05T02:00:0${tick++}.000Z`);
		await s.best.save('l1', best());
		const row = await db.best.get('l1');
		await s.best.save('l1', best());
		expect(await db.best.get('l1')).toEqual(row);
		expect([...(await s.best.all())]).toEqual([['l1', best()]]);
	});

	it('store: run save, get and clear work by plan id and keep the plan as built', async () => {
		const s = createStore(await fresh());
		const r = run('l1', '2026-12-05T01:00:00.000Z');
		await s.run.save('l1', r);
		expect(await s.run.get('l1')).toEqual(r);
		expect(await s.run.get('l2')).toBeUndefined();
		await s.run.save('p1', run('p1', '2026-12-05T03:00:00.000Z', 'practice'));
		expect(await s.run.get('p1')).toBeUndefined(); // a practice set is never saved (F-187)
		await s.run.clear('l1');
		expect(await s.run.get('l1')).toBeUndefined();
	});

	it('store: run.latest gives the run with the newest savedAt', async () => {
		const s = createStore(await fresh());
		expect(await s.run.latest()).toBeUndefined();
		await s.run.save('l1', run('l1', '2026-12-05T01:00:00.000Z'));
		await s.run.save('l2', run('l2', '2026-12-05T03:00:00.000Z'));
		await s.run.save('l3', run('l3', '2026-12-05T02:00:00.000Z'));
		expect((await s.run.latest())?.plan.id).toBe('l2');
	});

	it('store: notes.all gives the saved notes', async () => {
		const s = createStore(await fresh());
		const a = { sign: 'a', missed: true, missedAt: '2026-12-05T01:00:00.000Z', firstTryPass: false };
		const b = { sign: 'b', missed: false, missedAt: null, firstTryPass: true };
		await s.notes.save(a);
		await s.notes.save(b);
		await s.notes.save({ ...a, missed: false, missedAt: null });
		expect(await s.notes.all()).toEqual([{ ...a, missed: false, missedAt: null }, b]);
	});

	it('store: badges.add twice keeps the first date', async () => {
		const s = createStore(await fresh());
		await s.badges.add('first-steps', '2026-12-05T01:00:00.000Z');
		await s.badges.add('first-steps', '2026-12-06T01:00:00.000Z');
		expect(await s.badges.all()).toEqual([{ id: 'first-steps', at: '2026-12-05T01:00:00.000Z' }]);
	});

	it('store: a field that data-model.md does not name is not written', async () => {
		const db = await fresh();
		const s = createStore(db, () => '2026-12-05T02:00:00.000Z');
		const stray = { name: 'Juan', email: 'j@example.com' };
		await s.settings.save({ lang: 'ceb', ...stray });
		await s.best.save('l1', { ...best(), ...stray });
		const r = run('l1', '2026-12-05T01:00:00.000Z');
		await s.run.save('l1', { ...r, ...stray, state: { ...r.state, ...stray } });
		await s.notes.save({ sign: 'a', missed: false, missedAt: null, firstTryPass: true, ...stray });
		expect(await db.table('settings').toArray()).toEqual([{ key: 'app', lang: 'ceb' }]);
		expect(await db.best.get('l1')).toEqual({ id: 'l1', ...best(), changedAt: '2026-12-05T02:00:00.000Z' });
		expect(Object.keys((await db.run.get('l1')) ?? {}).sort()).toEqual(['plan', 'planId', 'savedAt', 'state']);
		expect((await db.run.get('l1'))?.state).toEqual(r.state);
		expect(await db.table('notes').get('a')).toEqual({ sign: 'a', missed: false, missedAt: null, firstTryPass: true });
	});

	it('store: a corrupt best row is ignored on read', async () => {
		const db = await fresh();
		await db.table('best').bulkPut([
			{ id: 'bad1', ...best(), stars: 'three' },
			{ id: 'bad2', quiz: 1 },
			{ id: 'bad3', ...best(), stars: 1e9 },
			{ id: 'bad4', ...best(), points: -5 },
			{ id: 'bad5', ...best(), passedAt: 'zzzz' },
			{ id: 'ok', ...best() }
		]);
		const good = run('r0', '2026-12-05T01:00:00.000Z');
		const crafted = (planId: string, steps: unknown[], savedAt = '2026-12-05T09:00:00.000Z') => ({
			planId,
			plan: { ...good.plan, id: planId, steps },
			state: { ...good.state, savedAt },
			savedAt
		});
		await db.table('run').bulkPut([
			{ planId: 'r1', plan: { id: 'r1' }, state: { v: 9 }, savedAt: 'x' },
			crafted('r2', [{ kind: 'camera', signs: 5 }, { kind: 'sign', sign: 'a' }]),
			crafted('r3', [{ kind: 'sign' }, { kind: 'sign', sign: 'a' }]),
			crafted('r4', [{ kind: 'match', id: 'q', sign: 'a', options: 'x' }, { kind: 'note' }]),
			crafted('r5', [{ kind: 'note' }, { kind: 'sign', sign: 'a' }], 'zzzz'),
			crafted('r6', []), // index 1 is past its last step
			{ planId: 'r0', ...good, savedAt: good.state.savedAt }
		]);
		const s = createStore(db);
		expect(await s.best.get('bad1')).toBeUndefined();
		expect([...(await s.best.all()).keys()]).toEqual(['ok']);
		for (const id of ['r1', 'r2', 'r3', 'r4', 'r5', 'r6']) expect(await s.run.get(id)).toBeUndefined();
		expect(await s.run.latest()).toEqual(good);
	});

	it('store: a run with camera answers (a sign, a skip and a not-passed mark) reads back equal', async () => {
		const s = createStore(await fresh());
		const base = run('r-cam', '2026-12-05T01:00:00.000Z');
		const camRun: SavedRun = {
			plan: { id: 'r-cam', activity: 'challenge', steps: [{ kind: 'camera', signs: ['a', 'b'] }] },
			state: {
				...base.state,
				index: 0,
				phase: 'camera',
				answers: [
					{ step: 0, right: true, sign: 'a' },
					{ step: 0, right: false, skipped: true },
					{ step: 0, right: false, notPassed: true }
				]
			}
		};
		await s.run.save('r-cam', camRun);
		expect(await s.run.get('r-cam')).toEqual(camRun);
	});

	it('store: a run whose camera answer has a sign that is not text is ignored on read', async () => {
		const db = await fresh();
		const base = run('r-bad-sign', '2026-12-05T01:00:00.000Z');
		await db.table('run').put({
			planId: 'r-bad-sign',
			plan: { id: 'r-bad-sign', activity: 'challenge', steps: [{ kind: 'camera', signs: ['a', 'b'] }] },
			state: { ...base.state, index: 0, phase: 'camera', answers: [{ step: 0, right: true, sign: 5 }] },
			savedAt: base.state.savedAt
		});
		expect(await createStore(db).run.get('r-bad-sign')).toBeUndefined();
	});

	it('store: refused storage keeps the run in memory and says so', async () => {
		const db = await fresh();
		const s = createStore(db);
		await s.best.save('l1', best());
		expect(s.mode()).toBe('device');
		vi.spyOn(db.run, 'put').mockRejectedValue(new DOMException('full', 'QuotaExceededError'));
		const r = run('l1', '2026-12-05T01:00:00.000Z');
		await s.run.save('l1', r);
		expect(s.mode()).toBe('memory');
		expect(await s.run.get('l1')).toEqual(r);
		expect(await s.best.get('l1')).toEqual(best()); // rows saved before the refusal still read
		await s.run.clear('l1');
		expect(await s.run.get('l1')).toBeUndefined();
	});

	it('store: check rejects while saved rows cannot be read, and passes again once they can', async () => {
		const db = await fresh();
		const s = createStore(db);
		await s.best.save('l1', best());
		await s.check();
		for (const part of ['best', 'run', 'notes', 'badges'] as const) {
			const broken = vi.spyOn(db[part], 'toArray').mockRejectedValue(new DOMException('lost', 'UnknownError'));
			await expect(s.check(), part).rejects.toThrow('lost');
			broken.mockRestore();
		}
		await s.check();
		expect(await s.best.get('l1')).toEqual(best());
		// A saved run is never taken for none, even when only its own row fails: a lesson would start again over it.
		vi.spyOn(db.run, 'get').mockRejectedValueOnce(new DOMException('lost', 'UnknownError'));
		await expect(s.run.get('l1')).rejects.toThrow('lost');
		db.close(); // the browser or another tab closed it: a new try opens it again
		await s.check();
		expect(await s.best.get('l1')).toEqual(best());
		await createStore(undefined).check(); // no database at all: the page works in memory
	});

	it('store: settings that cannot be read are never taken for none, and are there again once they can be', async () => {
		const db = await fresh();
		const s = createStore(db);
		await s.settings.save({ lang: 'fil', firstOpenDone: true });
		vi.spyOn(db.settings, 'get').mockRejectedValueOnce(new DOMException('lost', 'UnknownError'));
		await expect(s.settings.get()).rejects.toThrow('lost');
		expect(await s.settings.get()).toEqual({ lang: 'fil', firstOpenDone: true });
		db.close(); // the browser or another tab closed it: a new try opens it again
		expect(await s.settings.get()).toEqual({ lang: 'fil', firstOpenDone: true });
		expect(s.mode()).toBe('device');
		expect(await createStore(undefined).settings.get()).toBeUndefined(); // no database at all: the page works in memory
	});

	it('store: a database that fails to open falls back to memory', async () => {
		vi.spyOn(FslDb.prototype, 'open').mockRejectedValue(new Error('refused'));
		expect(await openDb()).toBeUndefined();
		vi.useFakeTimers();
		vi.spyOn(FslDb.prototype, 'open').mockReturnValue(new Promise(() => {}) as never); // an open that never settles
		const hung = openDb();
		await vi.advanceTimersByTimeAsync(5000);
		expect(await hung).toBeUndefined();
		vi.useRealTimers();
		const s = createStore(undefined);
		expect(s.mode()).toBe('memory');
		await s.badges.add('first-steps', '2026-12-05T01:00:00.000Z');
		expect(await s.badges.all()).toEqual([{ id: 'first-steps', at: '2026-12-05T01:00:00.000Z' }]);
	});
});

describe('persist', () => {
	afterEach(() => vi.unstubAllGlobals());
	const persist = async () => (await import('./persist.ts')).requestPersistence();

	it('persist: requestPersistence gives false when the browser has no storage.persist or refuses', async () => {
		vi.stubGlobal('navigator', {});
		expect(await persist()).toBe(false);
		vi.stubGlobal('navigator', { storage: { persist: () => Promise.resolve(false) } });
		expect(await persist()).toBe(false);
		vi.stubGlobal('navigator', { storage: { persist: () => Promise.reject(new Error('no')) } });
		expect(await persist()).toBe(false);
	});

	it('persist: requestPersistence gives true when granted', async () => {
		vi.stubGlobal('navigator', { storage: { persist: () => Promise.resolve(true) } });
		expect(await persist()).toBe(true);
	});
});

// settings.svelte.ts holds the page's one store, so each test loads the modules again.
async function page(o: { persist?: boolean; noDb?: boolean } = {}) {
	vi.stubGlobal('navigator', { storage: { persist: () => Promise.resolve(o.persist ?? false) } });
	if (o.noDb) vi.stubGlobal('indexedDB', undefined);
	vi.resetModules();
	const settings = await import('./settings.svelte.ts');
	const text = await import('./text.svelte.ts');
	const motion = await import('./motion.svelte.ts');
	const { store } = await import('./store.ts');
	return { ...settings, ...text, ...motion, store };
}

describe('settings', () => {
	afterEach(async () => {
		vi.unstubAllGlobals();
		await (await page()).store.settings.save({ lang: 'en', paused: false, firstOpenDone: false });
		vi.unstubAllGlobals();
	});

	it('settings: browserMayClear is true in memory mode or when persistence was not granted', async () => {
		let p = await page({ persist: false });
		await p.startDevice();
		await vi.waitFor(() => expect(p.storageInfo()).toEqual({ mode: 'device', persisted: false }));
		expect(p.browserMayClear()).toBe(true);

		p = await page({ persist: true });
		await p.startDevice();
		await vi.waitFor(() => expect(p.storageInfo()).toEqual({ mode: 'device', persisted: true }));
		expect(p.browserMayClear()).toBe(false);

		p = await page({ persist: true, noDb: true });
		await p.startDevice();
		await vi.waitFor(() => expect(p.storageInfo()).toEqual({ mode: 'memory', persisted: true }));
		expect(p.browserMayClear()).toBe(true);
	});

	it('settings: loadSettings sets the stored language and the stored pause choice', async () => {
		let p = await page();
		p.setTextLang('fil');
		p.setPaused(true);
		p.markFirstOpen();
		await vi.waitFor(async () => expect(await p.store.settings.get()).toMatchObject({ lang: 'fil', paused: true, firstOpenDone: true }));

		p = await page();
		expect([p.lang(), p.paused(), p.firstOpenDone()]).toEqual(['en', false, false]);
		await p.loadSettings();
		expect([p.lang(), p.paused(), p.firstOpenDone()]).toEqual(['fil', true, true]);
	});
});
