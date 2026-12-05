// The rule numbers, read straight from shared/rules/numbers.json (a rule in core takes them as an argument).
import type { Numbers } from '#lib/core/numbers.ts';
import numbersJson from '#shared/rules/numbers.json';

export const numbers: Numbers = numbersJson;
