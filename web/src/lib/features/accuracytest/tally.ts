import type { SignId } from '#lib/core/ids.ts';
import type { TryRow } from '#lib/data/accuracy.ts';

// The test-mode tally (S3-20a, FR-129): one line per sign, the tester's two marks side by side.
export type Counts = { matched: number; notMatched: number; cantSee: number };
export type TallyLine = { sign: SignId; correct: Counts; wrong: Counts };

const zero = (): Counts => ({ matched: 0, notMatched: 0, cantSee: 0 });

export function tallyLines(rows: readonly TryRow[]): TallyLine[] {
	const lines = new Map<SignId, TallyLine>();
	for (const r of rows) {
		const line = lines.get(r.sign) ?? { sign: r.sign, correct: zero(), wrong: zero() };
		const c = line[r.intent];
		c.matched += r.matched;
		c.notMatched += r.notMatched;
		c.cantSee += r.cantSee;
		lines.set(r.sign, line);
	}
	return [...lines.values()].sort((a, b) => (a.sign < b.sign ? -1 : a.sign > b.sign ? 1 : 0));
}
