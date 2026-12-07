import 'fake-indexeddb/auto';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { Best } from '#lib/core/rules/merge.ts';
import { FslDb } from './db.ts';
import { createStore, type OutboxItem } from './store.ts';

// Thin outbox (S4-03; FR-122, NFR-39; F-311, F-312). Each test opens its own database name.
let n = 0;
const fresh = async () => {
	const db = new FslDb(`outbox-test-${++n}`);
	await db.open();
	return db;
};
const best = (b: Partial<Best> = {}): Best => ({
	quiz: 4,
	stars: 3,
	points: 30,
	completed: true,
	quizPassed: true,
	signCheckPassed: false,
	passedAt: '2026-12-07T01:00:00.000Z',
	...b
});

describe('outbox', () => {
	afterEach(() => vi.restoreAllMocks());

	it('outbox: a best save with recording on writes the best row and one outbox row', async () => {
		const db = await fresh();
		const at = '2026-12-07T02:00:00.000Z';
		const s = createStore(db, () => at);
		s.outbox.record(true);
		const b = best();
		await s.best.save('lesson-alphabet-1', b);
		expect(await s.best.get('lesson-alphabet-1')).toEqual(b);
		expect(await s.outbox.list()).toEqual([
			{
				id: 'best:lesson-alphabet-1',
				kind: 'best',
				payload: { id: 'lesson-alphabet-1', kind: 'lesson', ...b, changedAt: at },
				createdAt: at
			}
		]);
	});

	it('outbox: with recording off a save writes no outbox row', async () => {
		const db = await fresh();
		const s = createStore(db, () => '2026-12-07T02:00:00.000Z');
		await s.best.save('lesson-alphabet-1', best());
		expect(await s.best.get('lesson-alphabet-1')).toEqual(best());
		expect(await s.outbox.list()).toEqual([]);
	});

	it('outbox: an equal save writes no second outbox row', async () => {
		const db = await fresh();
		let tick = 0;
		const s = createStore(db, () => `2026-12-07T02:00:0${tick++}.000Z`);
		s.outbox.record(true);
		await s.best.save('lesson-alphabet-1', best());
		await s.best.save('lesson-alphabet-1', best());
		const rows = await s.outbox.list();
		expect(rows).toHaveLength(1);
		expect(rows[0].createdAt).toBe('2026-12-07T02:00:00.000Z');
	});

	it('outbox: when the outbox write fails the best row is not written either', async () => {
		const db = await fresh();
		const s = createStore(db, () => '2026-12-07T02:00:00.000Z');
		s.outbox.record(true);
		vi.spyOn(db.outbox, 'put').mockRejectedValue(new Error('full'));
		await s.best.save('lesson-alphabet-1', best());
		expect(await db.best.count()).toBe(0);
		expect(await db.outbox.count()).toBe(0);
		expect(s.mode()).toBe('memory');
	});

	it('outbox: list gives the oldest first and remove deletes by id', async () => {
		const db = await fresh();
		const s = createStore(db);
		const late: OutboxItem = { id: 'best:lesson-alphabet-2', kind: 'best', payload: { id: 'lesson-alphabet-2' }, createdAt: '2026-12-07T03:00:00.000Z' };
		const early: OutboxItem = { id: 'best:lesson-alphabet-1', kind: 'best', payload: { id: 'lesson-alphabet-1' }, createdAt: '2026-12-07T01:00:00.000Z' };
		const mid: OutboxItem = { id: 'badge:first-steps', kind: 'badge', payload: { id: 'first-steps' }, createdAt: '2026-12-07T02:00:00.000Z' };
		await s.outbox.add(late);
		await s.outbox.add(early);
		await s.outbox.add(mid);
		expect((await s.outbox.list()).map((r) => r.id)).toEqual(['best:lesson-alphabet-1', 'badge:first-steps', 'best:lesson-alphabet-2']);
		await s.outbox.remove('badge:first-steps');
		expect((await s.outbox.list()).map((r) => r.id)).toEqual(['best:lesson-alphabet-1', 'best:lesson-alphabet-2']);
	});
});
