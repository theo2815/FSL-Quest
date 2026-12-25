import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { HandPoint } from './judge.ts';
import type { LiveFrame } from './signchecker.ts';
import { createSteady, STEADY_MS, type DrawnHand } from './steady.ts';

const hand: HandPoint[] = [[0.5, 0.5, 0]];
const seen = (matching = false): LiveFrame => ({ hand, aspect: 4 / 3, matching, ring: 0 });
const gone: LiveFrame = { hand: null, aspect: 4 / 3, matching: false, ring: 0 };

/** Plays one frame every `ms`, and says after each what is drawn: '-' no hand, 'w' white, 'g' green. */
function play(frames: string, ms = 33) {
	let drawn: DrawnHand | null = null;
	const steady = createSteady((d) => (drawn = d));
	const look = () => (drawn ? ((drawn).matching ? 'g' : 'w') : '-');
	let out = '';
	for (const f of frames) {
		steady.frame(f === '-' ? gone : seen(f === 'g'));
		out += look();
		vi.advanceTimersByTime(ms);
	}
	return { out, look, steady };
}

describe('steady', () => {
	beforeEach(() => void vi.useFakeTimers());
	afterEach(() => void vi.useRealTimers());

	it('camera-blink: one frame with no hand keeps the drawn hand and its colour', () => {
		expect(play('www-www').out).toBe('wwwwwww');
		expect(play('ggg-ggg').out).toBe('wgggggg');
		expect(play('ww-ww', 100).out).toBe('wwwww'); // a slow laptop, 10 frames a second
	});

	it('camera-blink: one stray frame does not turn the hand green or white', () => {
		expect(play('wwwgwwwwwwwwwwww').out).toBe('w'.repeat(16));
		expect(play('gggwggg').out).toBe('wgggggg');
	});

	it('camera-blink: the second matching frame in a row is green, also with a stray miss between, at any speed', () => {
		expect(play('wgg').out).toBe('wwg');
		expect(play('wgwg').out).toBe('wwwg');
		expect(play('wggg', 400).out).toBe('wwgg');
	});

	it('camera-blink: a hand that is really gone, or no longer matches, leaves after STEADY_MS, also when no frame follows', () => {
		expect(STEADY_MS).toBeLessThanOrEqual(250);
		for (const [frames, held, after] of [['gg-', 'g', '-'], ['ggw', 'g', 'w']]) {
			const { look } = play(frames, 0);
			vi.advanceTimersByTime(STEADY_MS - 1);
			expect(look()).toBe(held);
			vi.advanceTimersByTime(1);
			expect(look()).toBe(after);
		}
	});

	it('camera-blink: a hand that comes back after it left starts white', () => {
		expect(play('ggg---------g').out).toMatch(/^wgg.*-+w$/);
	});

	it('camera-blink: after stop() nothing is drawn any more', () => {
		const drawn = vi.fn();
		const steady = createSteady(drawn);
		steady.frame(seen());
		steady.frame(gone);
		steady.stop();
		drawn.mockClear();
		vi.advanceTimersByTime(1000);
		expect(drawn).not.toHaveBeenCalled();
	});
});
