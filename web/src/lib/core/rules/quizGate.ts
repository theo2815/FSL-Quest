import type { Numbers } from '#lib/core/numbers.ts';

/** FR-30: Sign Check opens after a Quick Quiz at numbers.json quizGate percent, in whole numbers. A total of 0 keeps it closed. */
export function gateOpen(correct: number, total: number, n: Numbers): boolean {
	return total > 0 && correct * 100 >= total * n.quizGate;
}
