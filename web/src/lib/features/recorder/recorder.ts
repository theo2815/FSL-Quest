import type { SignId } from '#lib/core/ids.ts';
import type { HandFrame } from '#lib/signcheck/eyes.ts';

// The recorder of hand points (S3-16, FR-42, FR-49, F-263, F-430): a study-build tool that saves one take of hand
// points per file. It keeps no picture: a frame with any field beyond t, light, aspect and hands is refused.

// The mark the study-only wall looks for (S3-07c, F-437): the screen binds it to an attribute so it reaches a study bundle.
export const STUDY_ONLY = 'FSLQ-STUDY-ONLY';
// The builder's number: 10 takes with the right hand, then 10 with the left, per letter. S3-17 says if more are needed.
export const TAKES_PER_HAND = 10;
// A take that gets no frame for its window plus this (a camera taken away, a hidden tab, a video that ends) finishes
// with the frames it has, so the page is never stuck.
export const TAKE_GRACE_MS = 5000;

const LESSONS: [string, string][] = [
	['a', 'e'],
	['f', 'j'],
	['k', 'o'],
	['p', 't'],
	['u', 'w'],
	['x', 'z']
];
const MOVING = new Set<SignId>(['sign-j', 'sign-z']);
export const LETTER_GROUPS: readonly {
	lesson: number;
	signs: readonly { id: SignId; moving: boolean }[];
}[] = LESSONS.map(([from, to], i) => ({
	lesson: i + 1,
	signs: Array.from({ length: to.charCodeAt(0) - from.charCodeAt(0) + 1 }, (_, k) => {
		const id = `sign-${String.fromCharCode(from.charCodeAt(0) + k)}`;
		return { id, moving: MOVING.has(id) };
	})
}));

// owner: the owner's own hands, from the camera. internet-temp: a video file from the internet, used until his own
// replaces it (plan log 2026-12-10); S3-06a refuses that claim wherever a file would enter the repo.
export type Recording = {
	version: 1;
	hands: 'owner' | 'internet-temp';
	sign: SignId;
	take: number;
	fps: number;
	frames: HandFrame[];
};

const finite = (n: unknown): n is number => typeof n === 'number' && Number.isFinite(n);
const exactKeys = (o: object, keys: string[]) => Object.keys(o).sort().join() === keys.join();

function checkFrame(f: HandFrame): void {
	if (typeof f !== 'object' || f === null || !(exactKeys(f, ['hands', 'light', 't']) || exactKeys(f, ['aspect', 'hands', 'light', 't'])))
		throw new Error('recorder: a frame holds only t, light, aspect and hands');
	if ('aspect' in f && !(finite(f.aspect) && f.aspect > 0)) throw new Error('recorder: aspect is not a number above 0');
	if (!finite(f.t)) throw new Error('recorder: t is not a number');
	if (!finite(f.light) || f.light < 0 || f.light > 1) throw new Error('recorder: light is not from 0 to 1');
	if (!Array.isArray(f.hands) || f.hands.length > 2) throw new Error('recorder: hands is a list of at most 2');
	for (const h of f.hands) {
		if (typeof h !== 'object' || h === null || !exactKeys(h, ['points', 'side'])) throw new Error('recorder: a hand holds only side and points');
		if (h.side !== 'left' && h.side !== 'right') throw new Error('recorder: a hand side is left or right');
		if (!Array.isArray(h.points) || h.points.length !== 21 || !h.points.every((p) => Array.isArray(p) && p.length === 3 && p.every(finite)))
			throw new Error('recorder: a hand has 21 points of 3 numbers');
	}
}

export function createRecorder(
	sign: SignId,
	take: number,
	windowMs: number,
	hands: Recording['hands']
): { add(frame: HandFrame): boolean; finish(): Recording } {
	if (hands !== 'owner' && hands !== 'internet-temp') throw new Error('recorder: hands is owner or internet-temp');
	const frames: HandFrame[] = [];
	return {
		add(frame) {
			checkFrame(frame);
			frames.push(frame);
			return frame.t - frames[0].t >= windowMs;
		},
		finish() {
			if (frames.length === 0) throw new Error('recorder: a take with no frame');
			const span = frames[frames.length - 1].t - frames[0].t;
			const fps = frames.length > 1 && span > 0 ? Math.round((1000 * (frames.length - 1)) / span) : 0;
			return { version: 1, hands, sign, take, fps, frames: [...frames] };
		}
	};
}

export function recordingFile(r: Recording): { name: string; text: string } {
	// A video take says so in its name too, so it never takes the name of the owner's own take.
	const source = r.hands === 'owner' ? '' : `${r.hands}.`;
	return { name: `${r.sign}.${r.take}.${source}hands.json`, text: JSON.stringify(r) };
}

export function framesWithHand(r: Recording): number {
	return r.frames.filter((f) => f.hands.length > 0).length;
}
