import type { Numbers } from './numbers.ts';

/** FR-37, FR-38: passed at numbers.json finalQuestPass percent of the items, in whole numbers; a skipped camera item is
 * simply not in correct. A total of 0 is never passed. Examples: shared/rules/final-quest.json. */
export const finalQuestPassed = (correct: number, total: number, n: Numbers): boolean => total > 0 && correct * 100 >= total * n.finalQuestPass;
