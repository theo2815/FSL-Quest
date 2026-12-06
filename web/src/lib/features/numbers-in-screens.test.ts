import { expect, it } from 'vitest';

// A limit lives in shared/rules/numbers.json, never typed into a screen (F-030, FR-133).
const files = import.meta.glob<string>(['./**/*.svelte', './**/main.ts'], { query: '?raw', eager: true, import: 'default' });

it('no screen types a length limit: maxlength takes its number from numbers.json', () => {
	expect(Object.keys(files).length).toBeGreaterThan(0);
	expect(Object.keys(files).filter((file) => /max[lL]ength=\{\d+\}/.test(files[file]))).toEqual([]);
});
