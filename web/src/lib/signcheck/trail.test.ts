import { afterEach, expect, it, vi } from 'vitest';
import { beginTrail, note, trail } from './trail.ts';

afterEach(() => vi.restoreAllMocks());

it('FR-42 trail: each step has its seconds, an error its own words cut short, and a new opening starts over', () => {
	let now = 1000;
	vi.spyOn(performance, 'now').mockImplementation(() => now);
	beginTrail();
	note('camera asked');
	now = 3540;
	note('camera did not open', new DOMException('Could not start video source', 'NotReadableError'));
	note('hand finder did not start', 'x'.repeat(500));
	expect(trail().slice(0, 2)).toEqual(['0.0 s camera asked', '2.5 s camera did not open: NotReadableError Could not start video source']);
	note('hand finder file did not run', new TypeError('Failed to fetch http://localhost:5173/@fs/C:/Users/Some%20Name/x.js (blocked)'));
	expect(trail()[3]).toBe('2.5 s hand finder file did not run: TypeError Failed to fetch <address> (blocked)');
	expect(trail()[2].length).toBeLessThan(200);
	beginTrail();
	expect(trail()).toEqual([]);
});
