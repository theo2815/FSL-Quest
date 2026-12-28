// What the drawn hand shows (camera-blink): one stray frame, with no hand or of the other colour, never makes it blink.
// The Ready words read it too, through the checker's state (webchecker.ts).
// A drawing value only: the judge, the ring and the cues read their own frames, never this. It holds one hand, for at
// most STEADY_MS after the hand is lost, and stop() lets go of it (FR-42).
import type { HandPoint } from './judge.ts';
import type { LiveFrame } from './signchecker.ts';

// Suggested value: longer than one lost frame at 5 frames a second, short enough that a hand that left goes at once.
export const STEADY_MS = 250;

export type DrawnHand = { hand: readonly HandPoint[]; aspect: number; matching: boolean; trail?: readonly HandPoint[] };

/** `draw` is called at every frame and when a hand or its green runs out; null: no hand. */
export function createSteady(draw: (d: DrawnHand | null) => void) {
	let drawn: DrawnHand | null = null;
	let green = false;
	let matched = false; // the last frame matched
	let goneTimer: ReturnType<typeof setTimeout> | undefined;
	let whiteTimer: ReturnType<typeof setTimeout> | undefined;

	const show = () => draw(drawn && { ...drawn, matching: green });
	function stop() {
		clearTimeout(goneTimer);
		clearTimeout(whiteTimer);
		goneTimer = whiteTimer = undefined;
		drawn = null;
		green = matched = false;
	}

	function frame(f: LiveFrame) {
		if (f.hand) {
			clearTimeout(goneTimer);
			goneTimer = undefined;
			drawn = { hand: f.hand, aspect: f.aspect, matching: false, trail: f.trail };
		} else if (drawn)
			goneTimer ??= setTimeout(() => {
				stop();
				show();
			}, STEADY_MS);
		// Green from the second matching frame, with at most one short miss between; white after STEADY_MS without one.
		if (f.matching) {
			green ||= matched || whiteTimer !== undefined;
			clearTimeout(whiteTimer);
			whiteTimer = undefined;
		} else if (green || matched)
			whiteTimer ??= setTimeout(() => {
				whiteTimer = undefined;
				green = false;
				show();
			}, STEADY_MS);
		matched = f.matching;
		show();
	}
	return { frame, stop };
}
