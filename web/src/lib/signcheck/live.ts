// The live feed (LH-2, F-454 to F-457): the hand and whether it matches the asked sign now, read from the judge's own
// mark of each frame of the try and its own run (frameTest, stepHold): no second test, so a full ring and a pass agree.
// Points live only in the last frame, the last half second of the try and, for a moving sign, its fingertip's last
// LIVE_TRAIL_MS: nothing is stored, logged or sent, and close() lets go of all of it (FR-42).
import type { Numbers } from '#lib/core/numbers.ts';
import { cantSeeReason, HOLD_START, stepHold, type FrameMark, type HandFrame, type HandPoint, type HoldRule, type HoldRun } from './judge.ts';
import type { LiveCue, LiveFeed, LiveFrame } from './signchecker.ts';

// Suggested values (LH-2). A cue must stay the same this long before it goes out: one stray frame never flickers the
// bubble or the announcement.
export const LIVE_STEADY_MS = 300;
// A live can't-see reason reads the try's last half second, and only when it holds enough frames to be fair.
export const LIVE_REASON_MS = 500;
export const LIVE_REASON_MIN = 5;
// A moving sign (SC-MOVE-1): how long the trail of its fingertip is. Suggested: a whole move at a usual speed.
export const LIVE_TRAIL_MS = 1200;
// The dark room (dark-room-message-1). Suggested: this long without a break under tooDarkBelow, then LIVE_STEADY_MS, so
// the message comes after about a second. It goes about half a second after the light is clearly over the line: 1.2 times,
// so a picture that moves around the line never makes it blink.
export const LIVE_DARK_MS = 700;
export const LIVE_LIGHT_MS = 200;
export const LIVE_LIGHT_OVER = 1.2;

/** The try a frame belongs to: the sign's hold rule and this frame's mark, set by tryOnce's collector (null: a move sign of version 1 or 2). */
export type LiveTry = Readonly<HoldRule> & { mark: FrameMark | null; /** A moving sign's fingertip: its place among the hand's points. */ readonly tip?: number };

function tell<T>(cbs: Set<(x: T) => void>, x: T) {
	for (const cb of [...cbs])
		try {
			cb(x);
		} catch {
			// A screen's mistake never stops the other screens or the try's frame collection (F-494).
		}
}

const sameCue = (a: LiveCue, b: LiveCue) => a.say === b.say && a.seen === b.seen && a.corner === b.corner;

export function createLive(n: Numbers['signCheck'], onClose: () => void = () => {}) {
	const frameCbs = new Set<(f: LiveFrame) => void>();
	const cueCbs = new Set<(c: LiveCue) => void>();
	let closed = false;
	// The last frame's hand, for a screen that opens between two frames: its drawn hand must not blink (camera-blink). With
	// no mark and an empty ring: those belong to a try.
	let last: LiveFrame | null = null;
	// The try the state below belongs to: a new try, a new sign or the end of a try starts it over (F-456).
	let at: LiveTry | null = null;
	let run: HoldRun = HOLD_START;
	let seen = false;
	let recent: { f: HandFrame; usable: boolean; made: number }[] = [];
	let trail: { t: number; at: HandPoint }[] = [];
	// Outside the try state: the room is dark or not, whatever try runs. turning is when the light last crossed over.
	let dark = false;
	let turning: number | null = null;
	let corner: LiveCue['corner'] = 'right';
	let shown: LiveCue = { say: null, seen: false, corner };
	let pending: { cue: LiveCue; since: number } | null = null;

	function steady(cue: LiveCue, t: number) {
		if (sameCue(cue, shown)) return void (pending = null);
		if (!pending || !sameCue(cue, pending.cue)) pending = { cue, since: t };
		if (t - pending.since < LIVE_STEADY_MS) return;
		shown = cue;
		pending = null;
		tell(cueCbs, cue);
	}

	function room({ light, t }: HandFrame) {
		if (light < n.tooDarkBelow * (dark ? LIVE_LIGHT_OVER : 1) === dark) return void (turning = null);
		turning ??= t;
		if (t - turning < (dark ? LIVE_LIGHT_MS : LIVE_DARK_MS)) return;
		dark = !dark;
		turning = null;
	}

	const feed: LiveFeed = {
		onFrame(cb) {
			if (closed) return () => {};
			if (last) tell(new Set([cb]), last);
			frameCbs.add(cb);
			return () => void frameCbs.delete(cb);
		},
		onCue(cb) {
			if (!closed) cueCbs.add(cb);
			return () => void cueCbs.delete(cb);
		},
		close() {
			if (closed) return;
			closed = true;
			frameCbs.clear();
			cueCbs.clear();
			at = last = null;
			recent = [];
			trail = [];
			pending = null;
			onClose();
		}
	};

	/** Every tracked frame from start() to stop(); `now` is the try in flight, its mark already set for this frame. */
	function frame(f: HandFrame, now: LiveTry | null) {
		if (closed) return;
		room(f);
		if (now !== at) [at, run, seen, recent, trail] = [now, HOLD_START, false, [], []];
		const m = now?.mark ?? null;
		if (now && m) {
			run = stepHold(run, m, now);
			seen ||= m.usable;
			recent.push({ f, usable: m.usable, made: m.made ?? 0 });
		}
		while (recent.length && recent[0].f.t <= f.t - LIVE_REASON_MS) recent.shift();
		// The tracker finds one hand (numHands 1 in tracker.worker.ts): the one the judge reads. A copy, so a screen that
		// changes a point never changes the try's answer.
		const hand = f.hands[0]?.points.map((p): HandPoint => [p[0], p[1], p[2]]) ?? null;
		// The picture is mirrored: a hand on the image's right shows on the screen's left, so the far corner is the right.
		if (hand) corner = hand.reduce((s, p) => s + p[0], 0) / hand.length > 0.5 ? 'right' : 'left';
		// A forgiving run can last holdMs and still lack good frames or the lead: its ring stays just short of full until the pass.
		const most = now && 'forgiveMs' in now ? 0.95 : 1;
		const tip = now?.tip;
		if (tip !== undefined) trail = [...trail.filter((p) => p.t > f.t - LIVE_TRAIL_MS), ...(hand && m?.usable ? [{ t: f.t, at: hand[tip] }] : [])];
		// A moving sign is not held: its ring is the part of the move made, and one frame that lost it never empties the ring.
		const made = Math.max(0, ...recent.map((r) => r.made));
		const ring = tip !== undefined ? made / 3 : run.passedAt !== null ? 1 : run.start === null || !now ? 0 : Math.min(most, Math.max(0, (f.t - run.start) / now.holdMs));
		last = { hand, aspect: f.aspect ?? 1, matching: false, ring: 0 };
		tell(frameCbs, { hand, aspect: f.aspect ?? 1, matching: tip !== undefined ? made > 0 : (m?.good ?? false), ring, ...(tip !== undefined && { trail: trail.map((p) => p.at) }) });
		const blind = recent.length >= LIVE_REASON_MIN && !recent.some((r) => r.usable);
		const reason = blind ? cantSeeReason(recent.map((r) => r.f), n) : null;
		// too-dark comes only from the room, which has its own steadiness and needs no try.
		const say = made > 0 ? 'move' : tip === undefined && run.start !== null ? 'hold' : dark ? 'too-dark' : reason === 'too-dark' ? null : reason;
		steady({ say, seen, corner }, f.t);
	}

	return { feed, frame };
}
