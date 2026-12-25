import { describe, expect, expectTypeOf, it } from 'vitest';
import type { Numbers } from '#lib/core/numbers.ts';
import numbersJson from '#shared/rules/numbers.json';
import type { FrameMark, HandFrame, HandPoint } from './judge.ts';
import { createLive, LIVE_REASON_MIN, LIVE_STEADY_MS, type LiveTry } from './live.ts';
import type { CantSeeReason, LiveCue, LiveFrame, LiveSay } from './signchecker.ts';

const n: Numbers['signCheck'] = numbersJson.signCheck;
const handAt = (x: number): HandPoint[] => Array.from({ length: 21 }, (_, i) => [x + (i % 5) * 0.02, 0.3 + Math.floor(i / 5) * 0.05, 0]);
const frame = (t: number, x: number | null = 0.5): HandFrame => ({ t, light: 0.5, aspect: 4 / 3, hands: x === null ? [] : [{ side: 'right', points: handAt(x) }] });
const mark = (t: number, good: boolean, usable = true): FrameMark => ({ t, light: 0.5, usable, good });
const aTry = (holdMs = 1000): LiveTry => ({ holdMs, mark: null });

function rig() {
	const live = createLive(n);
	const frames: LiveFrame[] = [];
	const cues: LiveCue[] = [];
	live.feed.onFrame((f) => frames.push(f));
	live.feed.onCue((c) => cues.push(c));
	// One frame of a try: its mark is set first, as tryOnce's collector does.
	const inTry = (on: LiveTry, t: number, good: boolean, usable = true, x: number | null = 0.5) => {
		on.mark = mark(t, good, usable);
		live.frame(frame(t, x), on);
	};
	return { live, frames, cues, inTry };
}

describe('live', () => {
	it('live: outside a try every frame comes with its hand and aspect, not matching and an empty ring', () => {
		const { live, frames } = rig();
		live.frame(frame(0), null);
		live.frame(frame(33, null), null);
		expect(frames).toEqual([
			{ hand: handAt(0.5), aspect: 4 / 3, matching: false, ring: 0 },
			{ hand: null, aspect: 4 / 3, matching: false, ring: 0 }
		]);
	});

	it('live: camera-blink a screen that opens later gets the last hand at once, with no mark and no ring; a closed feed gives none', () => {
		const { live, inTry } = rig();
		const on = aTry(300);
		for (const t of [0, 100, 200, 300]) inTry(on, t, true);
		const late: LiveFrame[] = [];
		live.feed.onFrame((f) => late.push(f));
		expect(late).toEqual([{ hand: handAt(0.5), aspect: 4 / 3, matching: false, ring: 0 }]);
		live.feed.close();
		live.feed.onFrame((f) => late.push(f));
		expect(late).toHaveLength(1);
	});

	it("live: in a try matching is the frame's own mark, and the ring fills with the run to holdMs", () => {
		const { frames, inTry } = rig();
		const on = aTry(1000);
		inTry(on, 0, false);
		inTry(on, 100, true);
		inTry(on, 350, true);
		inTry(on, 600, false);
		expect(frames.map((f) => [f.matching, f.ring])).toEqual([
			[false, 0],
			[true, 0],
			[true, 0.25],
			[false, 0]
		]);
	});

	it('live: the ring is full from the pass until the try answers, even when the hand slips (F-457)', () => {
		const { live, frames, inTry } = rig();
		const on = aTry(300);
		for (const t of [0, 100, 200, 300]) inTry(on, t, true);
		inTry(on, 400, false);
		live.frame(frame(450), null);
		expect(frames.map((f) => f.ring)).toEqual([0, 1 / 3, 2 / 3, 1, 1, 0]);
	});

	it('live: with a forgiving hold the ring keeps filling over a forgiven gap, and drops only when the gap is too long (SC-SMARTER-2b)', () => {
		const { frames, inTry } = rig();
		const on: LiveTry = { holdMs: 1000, forgiveMs: 250, minGood: 5, goodShare: 0.75, mark: null };
		for (const t of [0, 100, 200, 300]) inTry(on, t, true);
		inTry(on, 400, false); // forgiven: the last good frame is 100 ms ago
		inTry(on, 500, true);
		for (const t of [600, 700, 800]) inTry(on, t, false); // at 800 the last good frame is 300 ms ago
		expect(frames.map((f) => f.ring)).toEqual([0, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0]);
	});

	it('live: with a forgiving hold the ring is full only from the pass, never while good frames are still missing (SC-SMARTER-2b)', () => {
		const { frames, inTry } = rig();
		const on: LiveTry = { holdMs: 1000, forgiveMs: 250, minGood: 5, goodShare: 0.75, mark: null };
		// Two good frames, then a bad one: 8 of 11 good at 1000 ms and 9 of 12 at 1100 ms, the pass.
		for (let i = 0; i <= 9; i++) inTry(on, i * 100, i % 3 !== 2);
		inTry(on, 1000, true);
		expect(frames.at(-1)!.ring).toBeGreaterThan(0.9);
		expect(frames.at(-1)!.ring).toBeLessThan(1);
		inTry(on, 1100, true);
		expect(frames.at(-1)!.ring).toBe(1);
		inTry(on, 1200, false);
		expect(frames.at(-1)!.ring).toBe(1);
	});

	it('live: a new try starts over: no run, no ring and not seen carried from the last try (F-456)', () => {
		const { live, frames, cues, inTry } = rig();
		const first = aTry(1000);
		for (let t = 0; t <= 500; t += 50) inTry(first, t, true);
		expect(cues.at(-1)).toMatchObject({ say: 'hold', seen: true });
		const second = aTry(1000);
		inTry(second, 550, false, false);
		expect(frames.at(-1)).toMatchObject({ matching: false, ring: 0 });
		for (let t = 600; t <= 1400; t += 50) inTry(second, t, false, false, null);
		expect(cues.at(-1)).toMatchObject({ seen: false });
		live.frame(frame(1450), null);
		expect(frames.at(-1)?.ring).toBe(0);
	});

	it('live: a cue goes out only on a change that held for LIVE_STEADY_MS, so one stray frame never flickers it', () => {
		const { cues, inTry } = rig();
		const on = aTry(5000);
		inTry(on, 0, true);
		inTry(on, 100, false); // a slip shorter than the guard
		inTry(on, 150, true);
		for (let t = 200; t < 150 + LIVE_STEADY_MS; t += 50) inTry(on, t, true);
		expect(cues).toEqual([]);
		inTry(on, 150 + LIVE_STEADY_MS, true);
		expect(cues).toEqual([{ say: 'hold', seen: true, corner: 'right' }]);
		inTry(on, 500, true);
		expect(cues).toHaveLength(1);
	});

	it('live: a can\'t-see reason needs LIVE_REASON_MIN frames of the last half second and none usable', () => {
		const { cues, inTry } = rig();
		const on = aTry();
		for (let t = 0; t <= 100 * (LIVE_REASON_MIN - 2); t += 100) inTry(on, t, false, false, null);
		inTry(on, 1000, false, false, null); // the earlier frames are more than 500 ms old: the window holds one
		inTry(on, 1400, false, false, null);
		expect(cues).toEqual([]);
		for (let t = 1450; t <= 2000; t += 50) inTry(on, t, false, false, null);
		expect(cues).toEqual([{ say: 'no-hand', seen: false, corner: 'right' }]);
		for (let t = 2050; t <= 2500; t += 50) inTry(on, t, false, true);
		expect(cues.at(-1)).toEqual({ say: null, seen: true, corner: 'right' });
	});

	it('live: the cue corner is the top corner farthest from the hand on the mirrored screen', () => {
		const { live, cues } = rig();
		// Image x 0.2 is on the right of the mirrored screen: the far corner is the left one.
		for (let t = 0; t <= 400; t += 50) live.frame(frame(t, 0.2), null);
		expect(cues.at(-1)?.corner).toBe('left');
		for (let t = 450; t <= 850; t += 50) live.frame(frame(t, 0.7), null);
		expect(cues.at(-1)?.corner).toBe('right');
		// No hand: the corner stays where it was.
		for (let t = 900; t <= 1300; t += 50) live.frame(frame(t, null), null);
		expect(cues).toHaveLength(2);
	});

	it('live: a move sign (no mark) shows the hand only: never matching, no ring, no hold and no reason', () => {
		const { live, frames, cues } = rig();
		const on = aTry();
		for (let t = 0; t <= 1000; t += 50) live.frame(frame(t, null), on);
		expect(frames.every((f) => !f.matching && f.ring === 0)).toBe(true);
		expect(cues).toEqual([]);
	});

	it('live: a subscriber that throws never stops the others, and close drops every callback (F-494)', () => {
		const live = createLive(n);
		const got: number[] = [];
		live.feed.onFrame(() => {
			throw new Error('a broken screen');
		});
		const off = live.feed.onFrame(() => got.push(1));
		live.feed.onFrame(() => got.push(2));
		expect(() => live.frame(frame(0), null)).not.toThrow();
		expect(got).toEqual([1, 2]);
		off();
		live.frame(frame(33), null);
		expect(got).toEqual([1, 2, 2]);
		live.feed.close();
		live.frame(frame(66), null);
		expect(got).toEqual([1, 2, 2]);
	});

	it("live: a screen that changes the points it got never changes the try's frame (F-488)", () => {
		const live = createLive(n);
		live.feed.onFrame((f) => {
			(f.hand as HandPoint[])[0][0] = 9;
		});
		const f = frame(0);
		live.frame(f, null);
		expect(f.hands[0].points).toEqual(handAt(0.5));
	});

	it('live: close tells its owner once, so the checker lets the feed go', () => {
		let closed = 0;
		const live = createLive(n, () => closed++);
		live.feed.close();
		live.feed.close();
		expect(closed).toBe(1);
	});

	it('live: the live types carry no sign and no free string (FR-41, F-493, F-500)', () => {
		type StringKeys<T> = { [K in keyof T]-?: Extract<T[K], string> extends never ? never : K }[keyof T];
		expectTypeOf<keyof LiveCue>().toEqualTypeOf<'say' | 'seen' | 'corner'>();
		expectTypeOf<keyof LiveFrame>().toEqualTypeOf<'hand' | 'aspect' | 'matching' | 'ring'>();
		expectTypeOf<StringKeys<LiveCue>>().toEqualTypeOf<'say' | 'corner'>();
		expectTypeOf<StringKeys<LiveFrame>>().toEqualTypeOf<never>();
		expectTypeOf<LiveSay>().toEqualTypeOf<'hold' | CantSeeReason>();
		expectTypeOf<LiveCue['corner']>().toEqualTypeOf<'left' | 'right'>();
		// And what goes out holds nothing more than its type says.
		const { live, frames: sent, cues } = rig();
		for (let t = 0; t <= 400; t += 50) live.frame(frame(t, 0.2), null);
		expect(Object.keys(sent[0]).sort()).toEqual(['aspect', 'hand', 'matching', 'ring']);
		expect(Object.keys(cues[0]).sort()).toEqual(['corner', 'say', 'seen']);
	});
});
