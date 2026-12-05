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
/** A field is absent until it is set: no lang until the user chooses, no paused means "follow the device". */
export type SettingsRow = { lang?: LangCode; paused?: boolean; firstOpenDone?: boolean; shown?: string[] };
export type Store = {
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
	/** 'memory' when there is no database or storage refused a write: rows then live only as long as the page. */
	mode(): StoreMode;
};

const str = (v: unknown): v is string => typeof v === 'string';
const num = (v: unknown): v is number => typeof v === 'number' && Number.isFinite(v);
const bool = (v: unknown): v is boolean => typeof v === 'boolean';
const time = (v: unknown): v is string | null => v === null || str(v);
const obj = (v: unknown): v is Row => typeof v === 'object' && v !== null;
const oneOf = <T,>(list: readonly T[], v: unknown): v is T => list.includes(v as T);
const ACTIVITIES = ['lesson', 'challenge', 'final', 'practice', 'exam', 'redo'] as const;
const PHASES = ['learn', 'quiz', 'result', 'camera', 'done'] as const;

function settingsOf(r: Row): SettingsRow {
	const s: SettingsRow = {};
	if (oneOf(LANGS, r.lang)) s.lang = r.lang;
	if (bool(r.paused)) s.paused = r.paused;
	if (bool(r.firstOpenDone)) s.firstOpenDone = r.firstOpenDone;
	if (Array.isArray(r.shown) && r.shown.every(str)) s.shown = [...r.shown];
	return s;
}

function bestOf(r: Row | undefined): Best | undefined {
	if (!r || !num(r.quiz) || !num(r.stars) || !num(r.points) || !bool(r.completed) || !bool(r.quizPassed)) return undefined;
	if (!bool(r.signCheckPassed) || !time(r.passedAt)) return undefined;
	const { quiz, stars, points, completed, quizPassed, signCheckPassed, passedAt } = r;
	return { quiz, stars, points, completed, quizPassed, signCheckPassed, passedAt };
}

function planOf(p: unknown): Plan | undefined {
	if (!obj(p) || !str(p.id) || !oneOf(ACTIVITIES, p.activity) || !Array.isArray(p.steps)) return undefined;
	if (!p.steps.every((s) => obj(s) && str(s.kind)) || !(p.gateAfter === undefined || num(p.gateAfter))) return undefined;
	const plan: Plan = { id: p.id, activity: p.activity, steps: p.steps as Step[] }; // the steps as built
	return p.gateAfter === undefined ? plan : { ...plan, gateAfter: p.gateAfter };
}

function answerOf(a: unknown): Answer | undefined {
	if (!obj(a) || !num(a.step) || !bool(a.right) || !(a.skipped === undefined || a.skipped === true)) return undefined;
	return a.skipped ? { step: a.step, right: a.right, skipped: true } : { step: a.step, right: a.right };
}

function outcomeOf(o: unknown): RunOutcome | undefined {
	if (!obj(o) || !oneOf([0, 1, 2, 3] as const, o.stars) || !num(o.pointsAdded) || !bool(o.again) || !bool(o.passed)) return undefined;
	return { stars: o.stars, pointsAdded: o.pointsAdded, again: o.again, passed: o.passed };
}

function stateOf(s: unknown): RunState | undefined {
	if (!obj(s) || s.v !== 1 || !num(s.index) || !oneOf(PHASES, s.phase) || !Array.isArray(s.answers)) return undefined;
	if (!num(s.tries) || !num(s.matched) || !str(s.savedAt)) return undefined;
	const answers = s.answers.map(answerOf);
	const result = s.result === undefined ? undefined : outcomeOf(s.result);
	if (answers.some((a) => !a) || (s.result !== undefined && !result)) return undefined;
	const state: RunState = { v: 1, index: s.index, phase: s.phase, answers: answers as Answer[], tries: s.tries, matched: s.matched, savedAt: s.savedAt };
	return result ? { ...state, result } : state;
}

function runOf(r: Row | undefined): { planId: string; plan: Plan; state: RunState; savedAt: string } | undefined {
	const plan = planOf(r?.plan);
	const state = stateOf(r?.state);
	return r && str(r.planId) && str(r.savedAt) && plan && state ? { planId: r.planId, plan, state, savedAt: r.savedAt } : undefined;
}

function noteOf(r: Row | undefined): SignNote | undefined {
	if (!r || !str(r.sign) || !bool(r.missed) || !time(r.missedAt) || !bool(r.firstTryPass)) return undefined;
	return { sign: r.sign, missed: r.missed, missedAt: r.missedAt, firstTryPass: r.firstTryPass };
}

const badgeOf = (r: Row | undefined) => (r && str(r.id) && str(r.earnedAt) ? { id: r.id, at: r.earnedAt } : undefined);

type Part = 'settings' | 'best' | 'run' | 'notes' | 'badges';
const KEY: Record<Part, string> = { settings: 'key', best: 'id', run: 'planId', notes: 'sign', badges: 'id' };
const SETTINGS = 'app'; // the one settings row

function build(open: () => Promise<FslDb | undefined>, clock: Clock): Store {
	let db: FslDb | undefined;
	let refused: boolean | undefined; // undefined until opened; once a write is refused, writes stay in memory
	let opened: Promise<void> | undefined;
	const ready = () => (opened ??= open().then((d) => ((db = d), (refused = !d), undefined)));
	// Rows written while in memory, over the database's rows; null is a row removed.
	const mem: Record<Part, Map<string, Row | null>> = { settings: new Map(), best: new Map(), run: new Map(), notes: new Map(), badges: new Map() };
	let chain: Promise<unknown> = Promise.resolve();
	// Writes run one after another, so two read-then-write saves never lose each other's change.
	const queue = <T,>(f: () => Promise<T>): Promise<T> => {
		const p = chain.then(f);
		chain = p.catch(() => undefined);
		return p;
	};

	async function read(part: Part, key: string): Promise<Row | undefined> {
		await ready();
		if (mem[part].has(key)) return mem[part].get(key) ?? undefined;
		try {
			return db ? await db[part].get(key) : undefined;
		} catch {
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
	async function write(part: Part, key: string, row: Row | null): Promise<void> {
		await ready();
		if (db && !refused)
			try {
				await (row ? db[part].put(row) : db[part].delete(key));
				return;
			} catch {
				refused = true; // storage refused (full, or closed): the page goes on in memory, and browserMayClear says so
			}
		mem[part].set(key, row);
	}

	return {
		mode: () => (refused === false ? 'device' : 'memory'),
		settings: {
			get: async () => {
				const r = await read('settings', SETTINGS);
				return r && settingsOf(r);
			},
			save: (patch) =>
				queue(async () => {
					const now = (await read('settings', SETTINGS)) ?? {};
					await write('settings', SETTINGS, { key: SETTINGS, ...settingsOf({ ...now, ...patch }) });
				})
		},
		best: {
			get: async (id) => bestOf(await read('best', id)),
			all: async () => new Map((await readAll('best')).flatMap((r) => ((b) => (b && str(r.id) ? [[r.id, b] as const] : []))(bestOf(r)))),
			save: (id, b) =>
				queue(async () => {
					const stored = bestOf(await read('best', id));
					const merged = mergeBest(stored ?? b, b);
					// changedAt is the last change, so an equal result writes nothing.
					if (!stored || JSON.stringify(merged) !== JSON.stringify(stored)) await write('best', id, { id, ...merged, changedAt: clock() });
					return merged;
				})
		},
		run: {
			get: async (planId) => {
				const r = runOf(await read('run', planId));
				return r && { plan: r.plan, state: r.state };
			},
			save: (planId, r) =>
				queue(async () => {
					if (!isSaved(r.plan.activity)) return; // a practice set is never saved (F-187)
					const row = runOf({ planId, plan: r.plan, state: r.state, savedAt: r.state.savedAt });
					if (row) await write('run', planId, row);
				}),
			clear: (planId) => queue(() => write('run', planId, null)),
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
					if (row) await write('notes', row.sign, row);
				})
		},
		badges: {
			all: async () => (await readAll('badges')).flatMap((r) => badgeOf(r) ?? []),
			add: (id, at) =>
				queue(async () => {
					if (!badgeOf(await read('badges', id))) await write('badges', id, { id, earnedAt: at });
				})
		}
	};
}

/** The device database, or undefined when the browser has none or refuses to open it (a private window, a blocked site). */
export async function openDb(): Promise<FslDb | undefined> {
	if (typeof indexedDB === 'undefined') return undefined;
	try {
		const db = new FslDb();
		await db.open();
		return db;
	} catch {
		return undefined;
	}
}

const systemClock: Clock = () => new Date().toISOString();

/** A store over `db`, or over memory when there is none. Tests hand in a clock; the app uses the device's. */
export const createStore = (db?: FslDb, clock: Clock = systemClock): Store => build(() => Promise.resolve(db), clock);

/** The page's one store. It opens the database on its first use (startDevice), never at import. */
export const store: Store = build(openDb, systemClock);
export const storeMode = (): StoreMode => store.mode();
