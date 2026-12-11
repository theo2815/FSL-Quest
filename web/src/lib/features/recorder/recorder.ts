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

// Who the hands are (RG-2, F-443); every claim but owner stays local: S3-06a refuses it wherever a file would enter the repo.
// owner: the owner's own hands. volunteer: a consented development volunteer the researcher picks (OS-2b before any is
// recorded). internet-temp: a video file from the internet (plan log 2026-12-10). os2c-drive and os2c-kaggle: the two
// sources OS-2c cleared for a checker (owner, 2026-12-11); Kaggle stills are extracted outside this screen (RG-3a).
export const CAMERA_CLAIMS = ['owner', 'volunteer'] as const;
export const VIDEO_CLAIMS = ['internet-temp', 'os2c-drive'] as const;
const CLAIMS: readonly string[] = [...CAMERA_CLAIMS, ...VIDEO_CLAIMS, 'os2c-kaggle'];
export type Recording = {
	version: 1;
	hands: (typeof CAMERA_CLAIMS)[number] | (typeof VIDEO_CLAIMS)[number] | 'os2c-kaggle';
	sign: SignId;
	take: number;
	fps: number;
	frames: HandFrame[];
};

// A take's claim: the researcher's pick when it belongs to that input (a video file or the camera), else its first claim.
export function takeClaim(video: boolean, picked: Recording['hands'] | null): Recording['hands'] {
	const claims: readonly Recording['hands'][] = video ? VIDEO_CLAIMS : CAMERA_CLAIMS;
	return picked && claims.includes(picked) ? picked : claims[0];
}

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
	if (!CLAIMS.includes(hands)) throw new Error(`recorder: hands is one of ${CLAIMS.join(', ')}`);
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
	// A claim other than owner says so in the name too, so no two claims' take of one sign share a file name.
	const source = r.hands === 'owner' ? '' : `${r.hands}.`;
	return { name: `${r.sign}.${r.take}.${source}hands.json`, text: JSON.stringify(r) };
}

export function framesWithHand(r: Recording): number {
	return r.frames.filter((f) => f.hands.length > 0).length;
}
