import Dexie, { type Table } from 'dexie';
import type { SignId } from '#lib/core/ids.ts';

// Test mode's store (S3-20a, FR-129): study build only, walled out of every other build by S3-07c.
// Its own database, outside the five stores of data-model.md: a row is a sign, the tester's mark and three counts,
// never a hand point, frame, picture, time or person. Nothing here sends anything anywhere (NFR-20).

/** Kept in the export so no_samples.py finds the mark in any build that took this file in. */
export const STUDY_ONLY = 'FSLQ-STUDY-ONLY';

/** The tester's mark: signing the shown sign, or a wrong sign on purpose. */
export type Intent = 'correct' | 'wrong';
export type Outcome = 'matched' | 'not-matched' | 'cant-see';
/** `key` is `<sign>|<intent>`. */
export type TryRow = { key: string; sign: SignId; intent: Intent; matched: number; notMatched: number; cantSee: number };

export type AccuracyStore = {
	addTry(sign: SignId, intent: Intent, outcome: Outcome): Promise<void>;
	readTries(): Promise<TryRow[]>;
	exportTries(): Promise<string>;
	clearTries(): Promise<void>;
};

export class AccuracyDb extends Dexie {
	declare tries: Table<TryRow, string>;

	constructor(name = 'fslq-accuracy') {
		super(name);
		this.version(1).stores({ tries: 'key' });
	}
}

const FIELD: Record<Outcome, 'matched' | 'notMatched' | 'cantSee'> = { matched: 'matched', 'not-matched': 'notMatched', 'cant-see': 'cantSee' };
const INTENTS: readonly Intent[] = ['correct', 'wrong'];
// The content's sign ID shape (tools/content.py), with a cap so nothing long is stored.
const SIGN_ID = /^sign-[a-z0-9-]{1,40}$/;
const count = (v: unknown) => (Number.isSafeInteger(v) && (v as number) >= 0 ? (v as number) : 0);

/** A row as IndexedDB gives it back can be edited in the browser's tools: keep only the six fields, or drop it. */
function clean(r: Partial<TryRow>): TryRow | null {
	if (typeof r.sign !== 'string' || !SIGN_ID.test(r.sign) || !INTENTS.includes(r.intent as Intent) || r.key !== `${r.sign}|${r.intent}`) return null;
	return { key: r.key, sign: r.sign, intent: r.intent as Intent, matched: count(r.matched), notMatched: count(r.notMatched), cantSee: count(r.cantSee) };
}

export function createAccuracy(db?: AccuracyDb): AccuracyStore {
	// Opened on first use, never when this file is imported.
	let open = db;
	const get = () => (open ??= new AccuracyDb());

	const readTries = async () =>
		(await get().tries.toArray())
			.map(clean)
			.filter((r): r is TryRow => r !== null)
			.sort((a, b) => (a.sign === b.sign ? INTENTS.indexOf(a.intent) - INTENTS.indexOf(b.intent) : a.sign < b.sign ? -1 : 1));

	return {
		async addTry(sign, intent, outcome) {
			if (typeof sign !== 'string' || !SIGN_ID.test(sign) || !INTENTS.includes(intent) || !Object.hasOwn(FIELD, outcome)) {
				throw new Error('accuracy: not a sign, mark and outcome');
			}
			const field = FIELD[outcome];
			const d = get();
			const key = `${sign}|${intent}`;
			await d.transaction('rw', d.tries, async () => {
				const row = clean((await d.tries.get(key)) ?? {}) ?? { key, sign, intent, matched: 0, notMatched: 0, cantSee: 0 };
				row[field] += 1;
				await d.tries.put(row);
			});
		},
		readTries,
		async exportTries() {
			return JSON.stringify({ version: 1, build: STUDY_ONLY, rows: await readTries() }, null, 2);
		},
		async clearTries() {
			await get().tries.clear();
		}
	};
}

export const accuracy: AccuracyStore = createAccuracy();
