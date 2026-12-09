import 'fake-indexeddb/auto';
import { describe, expect, it } from 'vitest';
import { AccuracyDb, createAccuracy, type Intent, type Outcome } from './accuracy.ts';
import { FslDb } from './db.ts';

// Test mode's own store (S3-20a, FR-129): counts per sign and mark only. Each test opens its own database name.
let n = 0;
const fresh = () => new AccuracyDb(`accuracy-test-${++n}`);
const KEYS = ['cantSee', 'intent', 'key', 'matched', 'notMatched', 'sign'];

describe('accuracy', () => {
	it('accuracy: addTry counts a matched correct try for a sign', async () => {
		const s = createAccuracy(fresh());
		await s.addTry('sign-a', 'correct', 'matched');
		await s.addTry('sign-a', 'correct', 'matched');
		expect(await s.readTries()).toEqual([{ key: 'sign-a|correct', sign: 'sign-a', intent: 'correct', matched: 2, notMatched: 0, cantSee: 0 }]);
	});

	it('accuracy: the same sign with a wrong-on-purpose mark keeps its own counts', async () => {
		const s = createAccuracy(fresh());
		await s.addTry('sign-b', 'correct', 'matched');
		await s.addTry('sign-b', 'wrong', 'not-matched');
		await s.addTry('sign-b', 'wrong', 'matched');
		expect(await s.readTries()).toEqual([
			{ key: 'sign-b|correct', sign: 'sign-b', intent: 'correct', matched: 1, notMatched: 0, cantSee: 0 },
			{ key: 'sign-b|wrong', sign: 'sign-b', intent: 'wrong', matched: 1, notMatched: 1, cantSee: 0 }
		]);
	});

	it('accuracy: a cant-see try adds to cantSee only', async () => {
		const s = createAccuracy(fresh());
		await s.addTry('sign-c', 'correct', 'cant-see');
		expect(await s.readTries()).toEqual([{ key: 'sign-c|correct', sign: 'sign-c', intent: 'correct', matched: 0, notMatched: 0, cantSee: 1 }]);
	});

	it('accuracy: a row holds exactly key, sign, intent, matched, notMatched and cantSee', async () => {
		const db = fresh();
		await createAccuracy(db).addTry('sign-d', 'wrong', 'not-matched');
		const stored = await db.tries.toArray();
		expect(stored).toHaveLength(1);
		expect(Object.keys(stored[0]).sort()).toEqual(KEYS);
	});

	it('accuracy: exportTries gives counts per sign and nothing else', async () => {
		const s = createAccuracy(fresh());
		await s.addTry('sign-z', 'correct', 'matched');
		await s.addTry('sign-a', 'wrong', 'cant-see');
		await s.addTry('sign-a', 'correct', 'not-matched');
		await s.addTry('sign-j', 'correct', 'matched');
		await s.addTry('sign-a', 'correct', 'matched');
		const text = await s.exportTries();
		const file = JSON.parse(text) as { version: unknown; build: unknown; rows: Record<string, unknown>[] };
		expect(Object.keys(file).sort()).toEqual(['build', 'rows', 'version']);
		expect(file.version).toBe(1);
		expect(file.build).toBe('FSLQ-STUDY-ONLY');
		expect(file.rows.map((r) => r.key)).toEqual(['sign-a|correct', 'sign-a|wrong', 'sign-j|correct', 'sign-z|correct']);
		for (const row of file.rows) {
			expect(Object.keys(row).sort()).toEqual(KEYS);
			for (const v of Object.values(row)) expect(typeof v === 'object').toBe(false);
		}
		expect(text).not.toMatch(/"t"|"points"|"frames"|\d{4}-\d{2}-\d{2}/);
	});

	it('accuracy: the test-mode database is its own: the normal database has no tries table and gets no row', async () => {
		await createAccuracy(fresh()).addTry('sign-e', 'correct', 'matched');
		const normal = new FslDb();
		await normal.open();
		// The five stores of data-model.md plus S4-03's outbox; never tries.
		expect(normal.tables.map((t) => t.name).sort()).toEqual(['badges', 'best', 'notes', 'outbox', 'run', 'settings']);
		for (const t of normal.tables) expect(await t.count()).toBe(0);
		normal.close();
	});

	it('accuracy: addTry refuses anything but a sign ID, the two marks and the three outcomes', async () => {
		const db = fresh();
		const s = createAccuracy(db);
		const bad: [string, string, string][] = [
			['sign-a', 'correct', 'constructor'],
			['sign-a', 'correct', '__proto__'],
			['sign-a', 'maybe', 'matched'],
			['Sign A', 'correct', 'matched'],
			['sign-' + 'a'.repeat(100), 'correct', 'matched']
		];
		for (const [sign, intent, outcome] of bad) await expect(s.addTry(sign, intent as Intent, outcome as Outcome)).rejects.toThrow(/^accuracy:/);
		expect(await db.tries.count()).toBe(0);
	});

	it('accuracy: clearTries empties the counts', async () => {
		const s = createAccuracy(fresh());
		await s.addTry('sign-f', 'correct', 'matched');
		await s.clearTries();
		expect(await s.readTries()).toEqual([]);
	});

	it('accuracy: counts survive closing and opening the database again', async () => {
		const db = fresh();
		await createAccuracy(db).addTry('sign-g', 'wrong', 'matched');
		db.close();
		const again = new AccuracyDb(db.name);
		expect(await createAccuracy(again).readTries()).toEqual([
			{ key: 'sign-g|wrong', sign: 'sign-g', intent: 'wrong', matched: 1, notMatched: 0, cantSee: 0 }
		]);
	});
});
