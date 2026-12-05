import type { Numbers } from '#lib/core/numbers.ts';

/** FR-57: the stars of a Quick Quiz, in whole numbers so 59.9% is never rounded up. A total of 0 gives 0. */
export function starsFor(correct: number, total: number, n: Numbers): 0 | 1 | 2 | 3 {
	if (total <= 0) return 0;
	const reached = (percent: number) => correct * 100 >= total * percent;
	if (reached(n.stars.three)) return 3;
	if (reached(n.stars.two)) return 2;
	return reached(n.stars.one) ? 1 : 0;
}
