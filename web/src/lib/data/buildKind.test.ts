import { describe, expect, it } from 'vitest';
import { buildKind, indexable, previewLine } from './buildKind.ts';

describe('buildKind', () => {
	it('FR-21 buildKind: only dev and study show the preview line', () => {
		expect([previewLine('dev'), previewLine('study'), previewLine('normal')]).toEqual([true, true, false]);
	});

	it('FR-21 buildKind: only a normal build may be listed by search engines', () => {
		expect([indexable('dev'), indexable('study'), indexable('normal')]).toEqual([false, false, true]);
	});

	it('FR-21 buildKind: an unknown word throws', () => {
		expect(buildKind('normal')).toBe('normal');
		expect(() => buildKind('oops')).toThrow('unknown build kind');
	});
});
