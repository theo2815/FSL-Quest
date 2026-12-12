// A still live feed for the gallery samples only (LH-7, F-483): the hand-built hand below at a fixed look, so a review
// picture shows the skeleton and the ring without a camera. The app never opens it; the stand-in plays the same hand.
import type { HandPoint } from './judge.ts';
import type { LiveFeed } from './signchecker.ts';

// A hand-built open hand (never a person's): the wrist, then four points up each of five fanned fingers, in the
// tracker's order, in the middle of the picture.
export const MADE_UP_HAND: readonly HandPoint[] = [
	[0.5, 0.75, 0],
	...[-2, -1, 0, 1, 2].flatMap((k) =>
		[1, 2, 3, 4].map((j): HandPoint => [0.5 + k * 0.03 * (1 + j * 0.4), 0.7 - j * (k === -2 ? 0.04 : 0.06), 0])
	)
];

const LOOKS = { gone: [false, 0], away: [false, 0], half: [true, 0.5], full: [true, 1] } as const;

/** gone: no hand; away: seen, not matching, ring empty; half: matching, ring half full; full: matching, ring full. */
export function liveStill(look: keyof typeof LOOKS): LiveFeed {
	const [matching, ring] = LOOKS[look];
	return {
		onFrame(cb) {
			cb({ hand: look === 'gone' ? null : MADE_UP_HAND, aspect: 4 / 3, matching, ring });
			return () => {};
		},
		onCue: () => () => {},
		close: () => {}
	};
}
