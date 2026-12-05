import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';

export type SignNote = { sign: SignId; missed: boolean; missedAt: string | null; firstTryPass: boolean };

/**
 * FR-58, FR-67: a sign's note after one event. A miss in a quiz or a camera step puts it in the mistakes; the next right
 * answer anywhere, practice included, takes it out. A right answer for a sign with no note gives no note.
 */
export function applyNote(note: SignNote | undefined, sign: SignId, ev: 'missed' | 'right' | 'first-try-pass', at: string): SignNote | undefined {
	if (ev === 'missed') return { sign, missed: true, missedAt: at, firstTryPass: note?.firstTryPass ?? false };
	if (ev === 'first-try-pass') return { sign, missed: false, missedAt: null, firstTryPass: true };
	return note && { ...note, missed: false, missedAt: null };
}

/** FR-67: the 'Review my mistakes' set, the newest miss first, at most numbers.json practice.mistakesKept. */
export function mistakeSet(notes: readonly SignNote[], n: Numbers): SignId[] {
	// ISO times in UTC written alike sort as text; sort is stable, so a tie keeps list order.
	return notes
		.filter((x) => x.missed)
		.sort((a, b) => ((a.missedAt ?? '') < (b.missedAt ?? '') ? 1 : (a.missedAt ?? '') > (b.missedAt ?? '') ? -1 : 0))
		.slice(0, n.practice.mistakesKept)
		.map((x) => x.sign);
}
