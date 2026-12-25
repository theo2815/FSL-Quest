import type { Clock } from '#lib/core/clock.ts';
import type { Plan, Step } from '#lib/core/engine/plan.ts';
import type { Answer, RunOutcome, RunState, SavedRun } from '#lib/core/engine/state.ts';
import { isSaved, latestRun } from '#lib/core/engine/step.ts';
import type { BadgeId, LangCode } from '#lib/core/ids.ts';
import type { SignNote } from '#lib/core/notes.ts';
import { mergeBest, type Best } from '#lib/core/rules/merge.ts';
import { FslDb, type Row } from '#lib/data/db.ts';
import { LANGS } from '#lib/data/text.svelte.ts';

// What the device saves (vault _project/architecture/data-model.md, the device part; NFR-39, NFR-40). Rows hold IDs,
// counts, flags and ISO times only. Each save picks the named fields one by one, and each read checks a row's shape and
// skips one that does not fit: a user can edit the rows in the browser's tools.

export type StoreMode = 'device' | 'memory';
/** Unsent sync item (vault _project/architecture/data-model.md, sync-and-offline.md; FR-122). */
export type OutboxItem = { id: string; kind: 'best' | 'badge'; payload: Row; createdAt: string };
/** A field is absent until it is set: no lang until the user chooses, no paused means "follow the device". */
export type SettingsRow = { lang?: LangCode; paused?: boolean; firstOpenDone?: boolean; shown?: string[]; browserWarned?: boolean };
export type Store = {
	/** Rejects while the database is open and its rows cannot be read. A read never rejects, run.get and settings.get apart: it gives an
	 *  unreadable row as no row, so a page asks this first and never takes saved progress for none. */
	check(): Promise<void>;
	settings: { get(): Promise<SettingsRow | undefined>; save(patch: Partial<SettingsRow>): Promise<void> };
	best: { get(id: string): Promise<Best | undefined>; save(id: string, b: Best): Promise<Best>; all(): Promise<ReadonlyMap<string, Best>> };
	run: {
		get(planId: string): Promise<SavedRun | undefined>;
		save(planId: string, r: SavedRun): Promise<void>;
		clear(planId: string): Promise<void>;
		latest(): Promise<SavedRun | undefined>;
	};
	notes: { all(): Promise<SignNote[]>; save(n: SignNote): Promise<void> };
	badges: { all(): Promise<{ id: BadgeId; at: string }[]>; add(id: BadgeId, at: string): Promise<void> };
	outbox: { add(item: OutboxItem): Promise<void>; list(): Promise<OutboxItem[]>; remove(id: string): Promise<void>; record(on: boolean): void };
	/** 'memory' when there is no database or storage refused a write: rows then live only as long as the page. */
	mode(): StoreMode;
};

const str = (v: unknown): v is string => typeof v === 'string';
const count = (v: unknown): v is number => Number.isInteger(v) && (v as number) >= 0;
const bool = (v: unknown): v is boolean => typeof v === 'boolean';
const iso = (v: unknown): v is string => str(v) && /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(\.\d+)?Z$/.test(v); // the Clock's form
const time = (v: unknown): v is string | null => v === null || iso(v);
const obj = (v: unknown): v is Row => typeof v === 'object' && v !== null;
const oneOf = <T,>(list: readonly T[], v: unknown): v is T => list.includes(v as T);
const ACTIVITIES = ['lesson', 'challenge', 'final', 'practice', 'exam', 'redo'] as const;
const PHASES = ['learn', 'quiz', 'result', 'camera', 'done'] as const;

function settingsOf(r: Row): SettingsRow {
	const s: SettingsRow = {};
	if (oneOf(LANGS, r.lang)) s.lang = r.lang;
	if (bool(r.paused)) s.paused = r.paused;
	if (bool(r.firstOpenDone)) s.firstOpenDone = r.firstOpenDone;
	if (bool(r.browserWarned)) s.browserWarned = r.browserWarned; // the FR-127 warning was shown (S2-29b)
	if (Array.isArray(r.shown) && r.shown.every(str)) s.shown = [...r.shown];
	return s;
}

function bestOf(r: Row | undefined): Best | undefined {
	if (!r || !count(r.quiz) || !oneOf([0, 1, 2, 3], r.stars) || !count(r.points) || !bool(r.completed) || !bool(r.quizPassed)) return undefined;
	if (!bool(r.signCheckPassed) || !time(r.passedAt)) return undefined;
	const { quiz, stars, points, completed, quizPassed, signCheckPassed, passedAt } = r;
	return { quiz, stars, points, completed, quizPassed, signCheckPassed, passedAt };
}

const signs = (v: unknown): v is string[] => Array.isArray(v) && v.every(str);

function stepOf(x: unknown): Step | undefined {
	if (!obj(x)) return undefined;
	if (x.kind === 'note') return { kind: 'note' };
	if (x.kind === 'sign') return str(x.sign) ? { kind: 'sign', sign: x.sign } : undefined;
	if (x.kind === 'camera') return signs(x.signs) ? { kind: 'camera', signs: [...x.signs] } : undefined;
	if (x.kind !== 'watch-pick' && x.kind !== 'match') return undefined;
	return str(x.id) && str(x.sign) && signs(x.options) ? { id: x.id, kind: x.kind, sign: x.sign, options: [...x.options] } : undefined;
}

function planOf(p: unknown): Plan | undefined {
	if (!obj(p) || !str(p.id) || !oneOf(ACTIVITIES, p.activity) || !Array.isArray(p.steps)) return undefined;
	const steps = p.steps.map(stepOf);
	if (steps.some((x) => !x) || !(p.gateAfter === undefined || count(p.gateAfter))) return undefined;
	const plan: Plan = { id: p.id, activity: p.activity, steps: steps as Step[] }; // the steps as built
	return p.gateAfter === undefined ? plan : { ...plan, gateAfter: p.gateAfter };
}

function answerOf(a: unknown): Answer | undefined {
	if (!obj(a) || !count(a.step) || !bool(a.right)) return undefined;
	if (!(a.sign === undefined || str(a.sign))) return undefined;
	if (!(a.skipped === undefined || a.skipped === true)) return undefined;
	if (!(a.notPassed === undefined || a.notPassed === true)) return undefined;
	const out: Answer = { step: a.step, right: a.right };
	if (a.sign !== undefined) out.sign = a.sign;
	if (a.skipped) out.skipped = true;
	if (a.notPassed) out.notPassed = true;
	return out;
}

function outcomeOf(o: unknown): RunOutcome | undefined {
	if (!obj(o) || !oneOf([0, 1, 2, 3] as const, o.stars) || !count(o.pointsAdded) || !bool(o.again) || !bool(o.passed)) return undefined;
	return { stars: o.stars, pointsAdded: o.pointsAdded, again: o.again, passed: o.passed };
}

function stateOf(s: unknown): RunState | undefined {
	if (!obj(s) || s.v !== 1 || !count(s.index) || !oneOf(PHASES, s.phase) || !Array.isArray(s.answers)) return undefined;
	if (!count(s.tries) || !count(s.matched) || !iso(s.savedAt)) return undefined;
	const answers = s.answers.map(answerOf);
	const result = s.result === undefined ? undefined : outcomeOf(s.result);
	if (answers.some((a) => !a) || (s.result !== undefined && !result)) return undefined;
	const state: RunState = { v: 1, index: s.index, phase: s.phase, answers: answers as Answer[], tries: s.tries, matched: s.matched, savedAt: s.savedAt };
	return result ? { ...state, result } : state;
}

function runOf(r: Row | undefined): { planId: string; plan: Plan; state: RunState; savedAt: string } | undefined {
	const plan = planOf(r?.plan);
	const state = stateOf(r?.state);
	return r && str(r.planId) && iso(r.savedAt) && plan && state && state.index <= plan.steps.length ? { planId: r.planId, plan, state, savedAt: r.savedAt } : undefined;
}

function noteOf(r: Row | undefined): SignNote | undefined {
	if (!r || !str(r.sign) || !bool(r.missed) || !time(r.missedAt) || !bool(r.firstTryPass)) return undefined;
	return { sign: r.sign, missed: r.missed, missedAt: r.missedAt, firstTryPass: r.firstTryPass };
}

const badgeOf = (r: Row | undefined) => (r && str(r.id) && iso(r.earnedAt) ? { id: r.id, at: r.earnedAt } : undefined);
const outboxOf = (r: Row | undefined): OutboxItem | undefined =>
	r && str(r.id) && oneOf(['best', 'badge'] as const, r.kind) && obj(r.payload) && !Array.isArray(r.payload) && iso(r.createdAt)
		? { id: r.id, kind: r.kind, payload: r.payload, createdAt: r.createdAt }
		: undefined;
const bestKind = (id: string): 'lesson' | 'challenge' | 'final' | undefined =>
	id.startsWith('lesson-') ? 'lesson' : id.startsWith('challenge-') ? 'challenge' : id.startsWith('final-') ? 'final' : undefined;

type Part = 'settings' | 'best' | 'run' | 'notes' | 'badges' | 'outbox';
const KEY: Record<Part, string> = { settings: 'key', best: 'id', run: 'planId', notes: 'sign', badges: 'id', outbox: 'id' };
const SETTINGS = 'app'; // the one settings row

function build(open: () => Promise<FslDb | undefined>, clock: Clock): Store {
	let db: FslDb | undefined;
	let refused: boolean | undefined; // undefined until opened; once a write is refused, writes stay in memory
	let opened: Promise<void> | undefined;
	// shortcut: record() is the pilot's switch; the session fact replaces it
	let recording = false;
	const ready = () => (opened ??= open().then((d) => ((db = d), (refused = !d), undefined)));
	// Rows written while in memory, over the database's rows; null is a row removed.
	const mem: Record<Part, Map<string, Row | null>> = {
		settings: new Map(),
		best: new Map(),
		run: new Map(),
		notes: new Map(),
		badges: new Map(),
		outbox: new Map()
	};
	let chain: Promise<unknown> = Promise.resolve();
	// Writes run one after another, so two read-then-write saves never lose each other's change.
	const queue = <T,>(f: () => Promise<T>): Promise<T> => {
		const p = chain.then(f);
		chain = p.catch(() => undefined);
		return p;
	};

	async function read(part: Part, key: string, strict = false): Promise<Row | undefined> {
		await ready();
		if (mem[part].has(key)) return mem[part].get(key) ?? undefined;
		try {
			if (strict && db && !db.isOpen()) await db.open(); // as check() does: a new try can work without a reload
			return db ? await db[part].get(key) : undefined;
		} catch (e) {
			if (strict) throw e;
			return undefined;
		}
	}
	async function readAll(part: Part): Promise<Row[]> {
		await ready();
		let rows: Row[] = [];
		try {
			rows = db ? await db[part].toArray() : [];
		} catch {
			// Unreadable: only the rows kept in memory.
		}
		const kept = rows.filter((r) => !mem[part].has(String(r[KEY[part]])));
		return [...kept, ...[...mem[part].values()].filter((r) => r !== null)];
	}
	// One read, then one write, in one database transaction, so a save from another tab in between is never lost
	// (NFR-39). next gives the new row, null to remove it, or undefined to leave it.
	async function update(
		part: Part,
		key: string,
		next: (old: Row | undefined) => Row | null | undefined,
		side?: (row: Row) => OutboxItem | undefined
	): Promise<void> {
		await ready();
		const t = db?.[part];
		if (db && t && !refused)
			try {
				const tables = side ? [t, db.outbox] : [t];
				await db.transaction('rw', tables, async () => {
					const row = next(await t.get(key));
					if (row !== undefined) await (row ? t.put(row) : t.delete(key));
					const extra = row && side ? side(row) : undefined;
					if (extra) await db!.outbox.put(extra);
				});
				return;
			} catch {
				refused = true; // storage refused (full, or closed): the page goes on in memory, and browserMayClear says so
			}
		const row = next(await read(part, key));
		if (row !== undefined) mem[part].set(key, row);
		const extra = row && side ? side(row) : undefined;
		if (extra) mem.outbox.set(extra.id, extra);
	}

	return {
		// shortcut: a read that fails in the moment after this one still gives no row; make the reads reject if that is ever seen
		check: async () => {
			await ready();
			if (db && !db.isOpen()) await db.open(); // closed by the browser or another tab: Try again can work without a reload
			if (db) await Promise.all([db.best, db.run, db.notes, db.badges].map((t) => t.toArray()));
		},
		mode: () => (refused === false ? 'device' : 'memory'),
		settings: {
			get: async () => {
				const r = await read('settings', SETTINGS, true);
				return r && settingsOf(r);
			},
			save: (patch) =>
				queue(() => update('settings', SETTINGS, (now) => ({ key: SETTINGS, ...settingsOf({ ...now, ...patch }) })))
		},
		best: {
			get: async (id) => bestOf(await read('best', id)),
			all: async () => new Map((await readAll('best')).flatMap((r) => ((b) => (b && str(r.id) ? [[r.id, b] as const] : []))(bestOf(r)))),
			save: (id, b) =>
				queue(async () => {
					let merged = b;
					const kind = recording ? bestKind(id) : undefined;
					await update(
						'best',
						id,
						(old) => {
							const stored = bestOf(old);
							merged = mergeBest(stored ?? b, b);
							// changedAt is the last change, so an equal result writes nothing.
							return stored && JSON.stringify(merged) === JSON.stringify(stored) ? undefined : { id, ...merged, changedAt: clock() };
						},
						kind
							? (row) => ({
									id: `best:${id}`,
									kind: 'best',
									payload: { id, kind, ...merged, changedAt: row.changedAt },
									createdAt: String(row.changedAt)
								})
							: undefined
					);
					return merged;
				})
		},
		run: {
			get: async (planId) => {
				const r = runOf(await read('run', planId, true));
				return r && { plan: r.plan, state: r.state };
			},
			save: (planId, r) =>
				queue(async () => {
					if (!isSaved(r.plan.activity)) return; // a practice set is never saved (F-187)
					const row = runOf({ planId, plan: r.plan, state: r.state, savedAt: r.state.savedAt });
					if (row) await update('run', planId, () => row);
				}),
			clear: (planId) => queue(() => update('run', planId, () => null)),
			latest: async () => {
				const r = latestRun((await readAll('run')).flatMap((x) => runOf(x) ?? []));
				return r && { plan: r.plan, state: r.state };
			}
		},
		notes: {
			all: async () => (await readAll('notes')).flatMap((r) => noteOf(r) ?? []),
			save: (n) =>
				queue(async () => {
					const row = noteOf(n);
					if (row) await update('notes', row.sign, () => row);
				})
		},
		badges: {
			all: async () => (await readAll('badges')).flatMap((r) => badgeOf(r) ?? []),
			add: (id, at) =>
				queue(() =>
					update('badges', id, (old) => (badgeOf(old) ? undefined : { id, earnedAt: at }))
				)
		},
		outbox: {
			add: (item) =>
				queue(async () => {
					const row = outboxOf(item);
					if (row) await update('outbox', row.id, () => row);
				}),
			list: async () =>
				(await readAll('outbox'))
					.flatMap((r) => outboxOf(r) ?? [])
					.sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt) || a.id.localeCompare(b.id)),
			remove: (id) => queue(() => update('outbox', id, () => null)),
			record: (on) => {
				recording = on;
			}
		}
	};
}

// An open that never settles (an upgrade blocked by an old tab, a known Safari hang) must not keep the page blank.
const OPEN_WAIT_MS = 3000;

/** The device database, or undefined when the browser has none, refuses to open it (a private window, a blocked site)
 *  or does not answer within OPEN_WAIT_MS. */
export async function openDb(): Promise<FslDb | undefined> {
	if (typeof indexedDB === 'undefined') return undefined;
	const db = new FslDb();
	const late = new Promise<false>((r) => setTimeout(() => r(false), OPEN_WAIT_MS));
	const opened = await Promise.race([db.open().then(() => true, () => false), late]);
	if (opened) return db;
	db.close();
	return undefined;
}

const systemClock: Clock = () => new Date().toISOString();

/** A store over `db`, or over memory when there is none. Tests hand in a clock; the app uses the device's. */
export const createStore = (db?: FslDb, clock: Clock = systemClock): Store => build(() => Promise.resolve(db), clock);

/** The page's one store. It opens the database on its first use (startDevice), never at import. */
export const store: Store = build(openDb, systemClock);
export const storeMode = (): StoreMode => store.mode();
