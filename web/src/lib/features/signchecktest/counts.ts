// The counts of the Sign Check test page (sign-check-test-page): how often each letter matched, in this browser only,
// under one key of its own. Never the learner's stores and never the study counts (S3-20b). A row holds letters, counts
// and reasons; no picture, hand point, time or person (FR-42, NFR-20).
import type { SignId } from '#lib/core/ids.ts';
import type { CantSeeReason, CheckerFailure, Hint } from '#lib/signcheck/index.ts';

/** The storage key, and the mark tools/no_samples.py --normal looks for: a normal build never holds it. */
export const TEST_PAGE = 'FSLQ-TEST-PAGE';

export type Why = CantSeeReason | Hint;
/** `signed` is the letter really made: `asked` for a correct try, another one for a wrong try, null when it was not picked. */
export type Row = { asked: SignId; signed: SignId | null; matched: number; tries: number; misses: Partial<Record<Why, number>> };
/** `frames` counts the steps between checked frames and `ms` the time they took, so frames a second is over every try. */
export type Counts = { rows: Row[]; files: string[]; frames: number; ms: number; size: [number, number] | null };
/** One finished try; `why` is null when it matched, and `frames` is every checked frame of it. */
export type TryDone = { asked: SignId; signed: SignId | null; why: Why | null; file: string; frames: number; ms: number; size: Counts['size'] };

export const EMPTY: Counts = { rows: [], files: [], frames: 0, ms: 0, size: null };

export const rowOf = (c: Counts, asked: SignId, signed: SignId | null) => c.rows.find((r) => r.asked === asked && r.signed === signed);
export const letterOf = (id: SignId) => id.replace(/^sign-/, '').toUpperCase();

/** The letters with no camera check, as "E, G"; empty once the camera checks them all. */
export const noCameraYet = (letters: readonly SignId[], signs: readonly SignId[]) => letters.filter((id) => !signs.includes(id)).map(letterOf).join(', ');

export function addTry(c: Counts, t: TryDone): Counts {
	const old = rowOf(c, t.asked, t.signed) ?? { asked: t.asked, signed: t.signed, matched: 0, tries: 0, misses: {} };
	const misses = t.why === null ? old.misses : { ...old.misses, [t.why]: (old.misses[t.why] ?? 0) + 1 };
	const row: Row = { ...old, matched: old.matched + (t.why === null ? 1 : 0), tries: old.tries + 1, misses };
	return {
		rows: [...c.rows.filter((r) => r.asked !== t.asked || r.signed !== t.signed), row],
		files: c.files.includes(t.file) ? c.files : [...c.files, t.file],
		// One frame alone has no rate.
		frames: c.frames + (t.frames > 1 ? t.frames - 1 : 0),
		ms: c.ms + (t.frames > 1 ? t.ms : 0),
		size: t.size ?? c.size
	};
}

const isCount = (v: unknown) => Number.isSafeInteger(v) && (v as number) >= 0;
const isSign = (v: unknown) => typeof v === 'string' && /^sign-[\w-]+$/.test(v);
const isRow = (r: Row) =>
	isSign(r.asked) &&
	(r.signed === null || isSign(r.signed)) &&
	isCount(r.matched) &&
	isCount(r.tries) &&
	r.matched <= r.tries &&
	Object.entries(r.misses).every(([why, n]) => Object.hasOwn(WHY, why) && isCount(n));

/** The stored counts; anything the browser's tools or an older page left that is not this shape reads as none. */
export function loadCounts(from: Pick<Storage, 'getItem'>): Counts {
	try {
		const c = JSON.parse(from.getItem(TEST_PAGE) ?? '') as Counts;
		const good =
			c.rows.every(isRow) &&
			// One row a pair: the screen's list is keyed by it.
			new Set(c.rows.map((r) => `${r.asked}|${r.signed}`)).size === c.rows.length &&
			Array.isArray(c.files) &&
			c.files.every((f) => typeof f === 'string' && /^version \d+ \([\w ]+\)$/.test(f)) &&
			isCount(c.frames) &&
			Number.isFinite(c.ms) &&
			c.ms >= 0 &&
			(c.size === null || (c.size.length === 2 && c.size.every(isCount)));
		if (!good) return EMPTY;
		const rows = c.rows.map(({ asked, signed, matched, tries, misses }) => ({ asked, signed, matched, tries, misses }));
		return { rows, files: c.files, frames: c.frames, ms: c.ms, size: c.size };
	} catch {
		return EMPTY;
	}
}

export function saveCounts(c: Counts, to: Pick<Storage, 'setItem'>): void {
	try {
		to.setItem(TEST_PAGE, JSON.stringify(c));
	} catch {
		// A browser that keeps nothing: the counts live as long as the page.
	}
}

// The copied text is a tool's report, in English on every language setting.
const WHY: Record<Why, string> = {
	'no-hand': 'no hand',
	'partly-out': 'hand partly outside',
	'too-dark': 'too dark',
	'too-far': 'too far',
	light: 'more light',
	distance: 'closer or farther',
	slower: 'sign slower',
	move: 'make the whole move'
};

/** The last opening of the camera check, in this page's memory only: where it stopped, and in which browser. */
export type Opening = { browser: string; steps: readonly string[]; problem: CheckerFailure | 'none, still opening' | null };

/** The counts as plain text: no rate or grade, no date, and nothing about the person. Of the device, only the camera's
 *  picture size, the checked frames a second, and the browser's name with the steps of the last opening, so one copy shows
 *  why a phone's camera did not open (phone-camera-web). It leaves the device only when the tester pastes it. */
export function reportText(c: Counts, signs: readonly SignId[], letters: readonly SignId[], opening?: Opening): string {
	const missed = (r: Row) => {
		const why = (Object.keys(WHY) as Why[]).filter((w) => r.misses[w]).map((w) => `${WHY[w]} ${r.misses[w]}`);
		return why.length ? `. Not matched: ${why.join(', ')}` : '';
	};
	const correct = signs.map((id) => rowOf(c, id, id)).filter((r) => r !== undefined);
	const untried = signs.filter((id) => !rowOf(c, id, id)).map(letterOf);
	const noCamera = noCameraYet(letters, signs);
	const wrong = c.rows.filter((r) => r.signed !== r.asked).sort((a, b) => `${a.asked}|${a.signed ?? '~'}`.localeCompare(`${b.asked}|${b.signed ?? '~'}`));
	const speed = c.ms > 0 ? `${((c.frames * 1000) / c.ms).toFixed(1)} frames a second` : 'not measured';
	return [
		'FSL QUEST, Sign Check test page',
		`Checker file: ${c.files.join(', then ') || 'no try yet'}`,
		`Camera: ${speed}${c.size ? `, picture ${c.size[0]} by ${c.size[1]}` : ''}`,
		'',
		'Correct tries (matched of tries)',
		...correct.map((r) => `${letterOf(r.asked)}: ${r.matched} of ${r.tries}${missed(r)}`),
		...(untried.length ? [`Not tried: ${untried.join(', ')}`] : []),
		...(noCamera ? [`No camera check yet: ${noCamera}`] : []),
		'',
		'Wrong on purpose (accepted of tries)',
		...wrong.map((r) => `${letterOf(r.asked)} asked, ${r.signed ? `${letterOf(r.signed)} signed` : 'letter not picked'}: ${r.matched} of ${r.tries} accepted${missed(r)}`),
		...(wrong.length ? [] : ['No tries']),
		...(opening ? ['', `Last problem: ${opening.problem ?? 'none'}`, 'Steps of the last opening:', ...(opening.steps.length ? opening.steps : ['none']), `Browser: ${opening.browser}`] : [])
	].join('\n');
}
