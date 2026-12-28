// The camera-run helper shared by the lesson, Challenge, Final Quest, Practice and camera-only holders (S3-12a; F-191,
// F-192, F-211, F-280, F-418). Owns when the checker starts and stops, the signing countdown, page-hide teardown and
// mapping the run's screen to the seven camera screens plus ItemNotPassedScreen. Never stores or logs camera frames,
// streams, hand points or brightness values (FR-42). In a lesson, the only caller that opens the live feed (LH-4, FR-129): it hands
// the feed to the screens untouched and keeps only the last cue, outside the screen state (F-454, F-491).
import type { Clock } from '#lib/core/clock.ts';
import type { Content, Sign } from '#lib/core/content.ts';
import type { Activity, Plan } from '#lib/core/engine/plan.ts';
import type { RunState } from '#lib/core/engine/state.ts';
import { advance } from '#lib/core/engine/step.ts';
import type { LangCode, SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { triesAction } from '#lib/core/tries.ts';
import { findSign, meaning } from '#lib/data/content.ts';
import {
	CheckerError,
	loadLimit,
	type CantSeeReason,
	type CheckerFailure,
	type Hint,
	type LiveCue,
	type LiveFeed,
	type SignChecker,
	type SignCheckerFactory
} from '#lib/signcheck/index.ts';
import type { CameraPermissionEvents, CameraPermissionState } from './CameraPermissionScreen.state.ts';
import type { CameraProblemEvents, CameraProblemState } from './CameraProblemScreen.state.ts';
import type { CheckerLoadingEvents, CheckerLoadingState } from './CheckerLoadingScreen.state.ts';
import type { ItemNotPassedEvents, ItemNotPassedState } from './ItemNotPassedScreen.state.ts';
import type { Count, Header, RowSign } from './main.ts';
import type { SignCheckReadyEvents, SignCheckReadyState } from './SignCheckReadyScreen.state.ts';
import type { SigningEvents, SigningState } from './SigningScreen.state.ts';
import type { SignMissedEvents, SignMissedState } from './SignMissedScreen.state.ts';
import type { SignPassedEvents, SignPassedState } from './SignPassedScreen.state.ts';

export type CameraOutcome =
	| { t: 'passed'; sign: SignId; tryNo: number }
	| { t: 'missed'; sign: SignId; tryNo: number }
	| { t: 'not-passed'; sign: SignId }
	| { t: 'skipped' }
	| { t: 'item-over' };

export type CameraScreen =
	| { kind: 'permission' }
	| { kind: 'loading'; failed?: 'load' | 'too-old' | 'stopped' }
	| { kind: 'problem'; problem: 'refused' | 'missing' | 'in-use' | 'blocked' }
	| { kind: 'ready'; at: number; tryNo: number; handsSeen: boolean }
	| { kind: 'signing'; at: number; tryNo: number; cantSee?: CantSeeReason }
	| { kind: 'nice'; at: number; tryNo: number }
	| { kind: 'passed'; at: number }
	| { kind: 'missed'; at: number; tryNo?: number; hint?: Hint; replay?: true; only?: 'skip' }
	| { kind: 'not-passed'; at: number };

export type CameraRun = {
	readonly screen: CameraScreen | null;
	readonly signs: readonly SignId[];
	readonly cameraOn: boolean;
	/** The checker is downloading its files for the first time: the loading screen says it can take long. */
	readonly downloading: boolean;
	/** The running checker's live picture, in memory only (FR-42); null unless the camera is on, and with the stand-in. */
	readonly stream: MediaStream | null;
	/** The open live feed, from start to stop; screens hand it to signcheck parts (LH-4). */
	readonly live: LiveFeed | null;
	/** The feed's last cue; NO_CUE while no feed is open. */
	readonly cue: LiveCue;
	begin: (signs: SignId[]) => void;
	allow: () => void;
	startTry: () => void;
	tryAgain: () => void;
	next: () => void;
	skip: () => void;
	stop: () => void;
	onChange: (cb: () => void) => () => void;
};

type ScreenView =
	| { screen: 'camera-permission'; state: CameraPermissionState; events: CameraPermissionEvents }
	| { screen: 'checker-loading'; state: CheckerLoadingState; events: CheckerLoadingEvents }
	| { screen: 'sign-check-ready'; state: SignCheckReadyState; events: SignCheckReadyEvents }
	| { screen: 'signing'; state: SigningState; events: SigningEvents }
	| { screen: 'sign-passed'; state: SignPassedState; events: SignPassedEvents }
	| { screen: 'sign-missed'; state: SignMissedState; events: SignMissedEvents }
	| { screen: 'camera-problem'; state: CameraProblemState; events: CameraProblemEvents }
	| { screen: 'item-not-passed'; state: ItemNotPassedState; events: ItemNotPassedEvents };

export type CameraView = ScreenView & { live: LiveFeed | null; cue: LiveCue };

// Suggested (LH-8, F-499): long enough to see "Nice!", under a second so the flow never feels slower (design § Q2).
export const NICE_MS = 800;
// Suggested (LH-8): a second Skip tap this soon after Skip moved on to the passed screen is the same tap twice, and
// would skip the rest of a Challenge row the learner did not mean to skip.
export const SKIP_TWICE_MS = 500;

const NO_CUE: LiveCue = { say: null, seen: false, corner: 'right' };

const CAMERA_SCREENS: ReadonlySet<string> = new Set([
	'camera-permission',
	'checker-loading',
	'sign-check-ready',
	'signing',
	'sign-passed',
	'sign-missed',
	'camera-problem',
	'item-not-passed'
]);

const PROBLEM_FAILURES: ReadonlySet<string> = new Set<CheckerFailure>(['refused', 'missing', 'in-use', 'blocked']);
const LOADING_FAILURES: ReadonlySet<string> = new Set<CheckerFailure>(['load', 'too-old', 'stopped']);
const VALID_HINTS: ReadonlySet<string> = new Set<Hint>(['light', 'distance', 'slower', 'move']);
const VALID_CANT_SEE: ReadonlySet<string> = new Set<CantSeeReason>(['no-hand', 'partly-out', 'too-dark', 'too-far']);

const isProblemFailure = (f: string): f is 'refused' | 'missing' | 'in-use' | 'blocked' => PROBLEM_FAILURES.has(f);
const isLoadingFailure = (f: string): f is 'load' | 'too-old' | 'stopped' => LOADING_FAILURES.has(f);
const isValidHint = (h: unknown): h is Hint => typeof h === 'string' && VALID_HINTS.has(h);
const isValidCantSee = (r: unknown): r is CantSeeReason => typeof r === 'string' && VALID_CANT_SEE.has(r);

export function isCameraView(v: { screen: string }): v is CameraView {
	return CAMERA_SCREENS.has(v.screen);
}

export function createCameraRun(opts: {
	checker: SignCheckerFactory;
	numbers: Numbers;
	clock: Clock;
	activity: Activity;
	onOutcome: (o: CameraOutcome) => Promise<void>;
}): CameraRun {
	const listeners = new Set<() => void>();
	let screen: CameraScreen | null = null;
	let signs: SignId[] = [];
	let at = 0;
	let misses: number[] = [];
	let allowed = false;
	let checker: SignChecker | null = null;
	let started = false;
	let unsubState: (() => void) | null = null;
	let live: LiveFeed | null = null;
	let unsubCue: (() => void) | null = null;
	let cue: LiveCue = NO_CUE;
	let unsubCamera: (() => void) | undefined;
	let endLoadLimit: (() => void) | null = null;
	let cantSeeTimer: ReturnType<typeof setTimeout> | null = null;
	let niceTimer: ReturnType<typeof setTimeout> | null = null;
	// The cancelGen of the pass being saved, or null: a Skip tap then only moves on to the passed screen, since a skip
	// recorded now would land on the next sign (F-473). A token, so an older run's save never clears a newer one's.
	let saving: number | null = null;
	let skipWhileSaving = false;
	let movedOnAt = -Infinity;
	let exitListenersOn = false;
	let skipping = false;
	let gen = 0;
	let cancelGen = 0;

	const emit = () => {
		for (const cb of [...listeners]) cb();
	};

	const batchTryNo = (signMisses: number) => (signMisses % opts.numbers.tries.base) + 1;

	const clearLoadTimer = () => {
		endLoadLimit?.();
		endLoadLimit = null;
	};

	const clearCantSeeTimer = () => {
		if (cantSeeTimer !== null) {
			clearTimeout(cantSeeTimer);
			cantSeeTimer = null;
		}
	};

	const clearNiceTimer = () => {
		if (niceTimer !== null) {
			clearTimeout(niceTimer);
			niceTimer = null;
		}
	};

	// The one fact every camera mark is drawn from (FR-54), also while the checker loads.
	const isCameraOn = (): boolean => checker?.cameraOn?.() ?? started;

	const stopChecker = () => {
		gen += 1;
		clearLoadTimer();
		clearCantSeeTimer();
		clearNiceTimer();
		unsubCamera?.();
		unsubCamera = undefined;
		if (unsubState) {
			unsubState();
			unsubState = null;
		}
		unsubCue?.();
		unsubCue = null;
		live?.close();
		live = null;
		cue = NO_CUE;
		started = false;
		if (checker) {
			const c = checker;
			checker = null;
			c.stop();
		}
	};

	const park = () => {
		if (!screen || skipping || screen.kind === 'not-passed') return;
		if (screen.kind === 'passed' || screen.kind === 'nice') {
			stopChecker();
			if (at + 1 < signs.length) {
				at += 1;
				screen = { kind: 'permission' };
			} else {
				screen = { kind: 'passed', at };
			}
			emit();
			return;
		}
		stopChecker();
		screen = { kind: 'permission' };
		emit();
	};

	const onVisibility = () => {
		if (typeof document !== 'undefined' && document.visibilityState === 'hidden') park();
	};

	const onPageHide = () => park();

	const registerExitListeners = () => {
		if (exitListenersOn || typeof document === 'undefined') return;
		document.addEventListener('visibilitychange', onVisibility);
		if (typeof addEventListener === 'function') addEventListener('pagehide', onPageHide);
		exitListenersOn = true;
	};

	const removeExitListeners = () => {
		if (!exitListenersOn) return;
		if (typeof document !== 'undefined') document.removeEventListener('visibilitychange', onVisibility);
		if (typeof removeEventListener === 'function') removeEventListener('pagehide', onPageHide);
		exitListenersOn = false;
	};

	const failWith = (err: unknown) => {
		const raw = err instanceof CheckerError ? err.failure : 'load';
		if (isProblemFailure(raw)) {
			screen = { kind: 'problem', problem: raw };
		} else {
			screen = { kind: 'loading', failed: isLoadingFailure(raw) ? raw : 'load' };
		}
		emit();
	};

	/** Draws the screen. Ready, or a miss with a try left, needs the camera: a lost one shows the stopped screen, as in a try. */
	const drawIfCamera = () => {
		const needsCamera = screen?.kind === 'ready' || (screen?.kind === 'missed' && !screen.replay && !screen.only);
		if (!needsCamera || isCameraOn()) return emit();
		stopChecker();
		failWith(new CheckerError('stopped'));
	};

	function startChecker() {
		allowed = true;
		stopChecker();
		const myGen = gen;
		screen = { kind: 'loading' };
		emit();

		const c = opts.checker();
		checker = c;
		unsubState = c.onState((st) => {
			if (myGen !== gen || screen?.kind !== 'ready') return;
			const nextSeen = st === 'hands-seen';
			if (st === 'hands-seen' || st === 'ready') {
				if (screen.handsSeen !== nextSeen) {
					screen = { ...screen, handsSeen: nextSeen };
					emit();
				}
			}
		});

		unsubCamera = c.onCamera?.(drawIfCamera);

		endLoadLimit = loadLimit(c, opts.numbers.signCheck, () => {
			if (myGen !== gen) return;
			stopChecker();
			screen = { kind: 'loading', failed: 'load' };
			emit();
		});

		void c.start().then(
			() => {
				if (myGen !== gen) return;
				clearLoadTimer();
				started = true;
				live = c.openLive();
				unsubCue = live.onCue((next) => {
					if (myGen !== gen) return;
					const lightIsBack = cue.say === 'too-dark' && next.say !== 'too-dark';
					cue = next;
					// The hand, or the light, is back in the try after a can't-see answer: ask for the sign again, still no try used (F-471).
					if (screen?.kind === 'signing' && screen.cantSee && (next.seen || (lightIsBack && screen.cantSee === 'too-dark'))) screen = { kind: 'signing', at: screen.at, tryNo: screen.tryNo };
					emit();
				});
				screen = { kind: 'ready', at, tryNo: batchTryNo(misses[at]), handsSeen: c.state === 'hands-seen' };
				drawIfCamera();
			},
			(err: unknown) => {
				if (myGen !== gen) return;
				stopChecker();
				failWith(err);
			}
		);
	}

	function begin(nextSigns: SignId[]) {
		if (nextSigns.length === 0 || skipping) return;
		cancelGen += 1;
		stopChecker();
		signs = [...nextSigns];
		at = 0;
		misses = nextSigns.map(() => 0);
		registerExitListeners();
		if (!allowed) {
			screen = { kind: 'permission' };
			emit();
		} else {
			startChecker();
		}
	}

	function allow() {
		if (!screen || skipping || signs.length === 0) return;
		if (
			screen.kind !== 'permission' &&
			screen.kind !== 'problem' &&
			!(screen.kind === 'loading' && screen.failed && screen.failed !== 'too-old') &&
			!(screen.kind === 'missed' && screen.replay)
		) {
			return;
		}
		startChecker();
	}

	function runAttempt(myGen: number, myCancelGen: number, sign: SignId, tryNo: number, cantSee?: CantSeeReason) {
		if (myGen !== gen || !checker || !started) return;
		clearCantSeeTimer();
		screen = { kind: 'signing', at, tryNo, ...(cantSee ? { cantSee } : {}) };
		emit();

		void checker.tryOnce(sign, opts.numbers.signCheck.tryWindowSeconds * 1000).then(
			async (ans: unknown) => {
				if (myGen !== gen) return;
				if (typeof ans !== 'object' || ans === null || !('kind' in ans)) {
					stopChecker();
					failWith(new CheckerError('stopped'));
					return;
				}
				const a = ans as { kind: unknown; reason?: unknown; hint?: unknown };
				if (a.kind === 'cant-see') {
					if (!isValidCantSee(a.reason)) {
						stopChecker();
						failWith(new CheckerError('stopped'));
						return;
					}
					const reason = a.reason;
					screen = { kind: 'signing', at, tryNo, cantSee: reason };
					emit();
					// Yield to the event loop before retrying so rapid cant-see answers never starve Skip for now (FR-45).
					cantSeeTimer = setTimeout(() => {
						cantSeeTimer = null;
						runAttempt(myGen, myCancelGen, sign, tryNo, reason);
					}, 0);
					return;
				}
				if (a.kind === 'matched') {
					const totalTryNo = misses[at] + 1;
					saving = myCancelGen;
					skipWhileSaving = false;
					try {
						await opts.onOutcome({ t: 'passed', sign, tryNo: totalTryNo });
					} catch {
						if (saving === myCancelGen) saving = null;
						if (myCancelGen !== cancelGen) return;
						stopChecker();
						failWith(new CheckerError('stopped'));
						return;
					}
					if (saving === myCancelGen) saving = null;
					if (myCancelGen !== cancelGen) return;
					// Skip already showed the passed screen during the save; a park or Next since then has moved on from it.
					if (skipWhileSaving) return;
					if (myGen !== gen) {
						// Parked while saving the passed answer: advance past this sign or stay on passed with camera off.
						if (at + 1 < signs.length) {
							at += 1;
							screen = { kind: 'permission' };
						} else {
							screen = { kind: 'passed', at };
						}
						emit();
						return;
					}
					screen = { kind: 'nice', at, tryNo };
					emit();
					niceTimer = setTimeout(() => {
						niceTimer = null;
						if (myGen !== gen || screen?.kind !== 'nice') return;
						screen = { kind: 'passed', at };
						emit();
					}, NICE_MS);
					return;
				}
				if (a.kind !== 'not-matched' || !isValidHint(a.hint)) {
					stopChecker();
					failWith(new CheckerError('stopped'));
					return;
				}
				const hint = a.hint;
				const before = misses[at];
				const action = triesAction({ activity: opts.activity, misses: before, canSee: true }, opts.numbers);
				const nextMisses = before + 1;
				const totalTryNo = nextMisses;
				const outcome: CameraOutcome =
					action === 'not-passed-next-item' ? { t: 'not-passed', sign } : { t: 'missed', sign, tryNo: totalTryNo };
				try {
					await opts.onOutcome(outcome);
				} catch {
					if (myCancelGen !== cancelGen) return;
					stopChecker();
					failWith(new CheckerError('stopped'));
					return;
				}
				if (myCancelGen !== cancelGen) return;
				misses[at] = nextMisses;
				if (action === 'not-passed-next-item') {
					stopChecker();
					screen = { kind: 'not-passed', at };
					emit();
					return;
				}
				if (myGen !== gen) return;
				if (action === 'try-again') {
					screen = { kind: 'missed', at, tryNo: batchTryNo(misses[at]), hint };
					drawIfCamera();
				} else if (action === 'replay-demo-then-3-more') {
					stopChecker();
					screen = { kind: 'missed', at, replay: true };
					emit();
				} else {
					screen = { kind: 'missed', at, hint, only: 'skip' };
					emit();
				}
			},
			(err: unknown) => {
				if (myGen !== gen) return;
				stopChecker();
				failWith(err instanceof CheckerError ? err : new CheckerError('stopped'));
			}
		);
	}

	function startTry() {
		if (!checker || !started || !screen || skipping) return;
		if (screen.kind !== 'ready' && !(screen.kind === 'missed' && !screen.replay && !screen.only)) return;
		runAttempt(gen, cancelGen, signs[at], batchTryNo(misses[at]));
	}

	function tryAgain() {
		if (!screen || skipping) return;
		if (screen.kind === 'problem') {
			startChecker();
			return;
		}
		if (screen.kind === 'loading') {
			if (screen.failed && screen.failed !== 'too-old') startChecker();
			return;
		}
		if (screen.kind === 'missed') {
			if (screen.only) return;
			if (screen.replay) {
				startChecker();
			} else {
				startTry();
			}
		}
	}

	function finishItem() {
		cancelGen += 1;
		stopChecker();
		// A holder may keep this screen while the item's end is saved: its camera marks go now (FR-54).
		emit();
		removeExitListeners();
		screen = null;
		emit();
		void opts.onOutcome({ t: 'item-over' }).catch(() => {});
	}

	function next() {
		if (!screen || skipping) return;
		if (screen.kind === 'passed') {
			if (at + 1 < signs.length) {
				at += 1;
				screen = { kind: 'ready', at, tryNo: batchTryNo(misses[at]), handsSeen: checker?.state === 'hands-seen' };
				drawIfCamera();
			} else {
				finishItem();
			}
			return;
		}
		if (screen.kind === 'not-passed') {
			finishItem();
		}
	}

	function skip() {
		if (!screen || skipping) return;
		// The pass is saved or being saved: Skip (and close) only move on to the passed screen; no skip is recorded (F-473).
		// The tap shows the passed screen at once, also when the save is slow or never ends (FR-45).
		if ((saving === cancelGen && screen.kind === 'signing') || screen.kind === 'nice') {
			if (screen.kind === 'signing') skipWhileSaving = true;
			clearNiceTimer();
			screen = { kind: 'passed', at: screen.at };
			movedOnAt = Date.now();
			emit();
			return;
		}
		if (screen.kind === 'passed' && Date.now() - movedOnAt < SKIP_TWICE_MS) return;
		skipping = true;
		cancelGen += 1;
		stopChecker();
		// The screen stays while the skip is saved: its camera marks go now (FR-54).
		emit();
		removeExitListeners();
		const skipGen = gen;
		void (async () => {
			try {
				await opts.onOutcome({ t: 'skipped' });
				if (skipGen !== gen) return;
				screen = null;
				emit();
				skipping = false;
				await opts.onOutcome({ t: 'item-over' });
			} catch {
				if (skipGen !== gen) return;
				failWith(new CheckerError('stopped'));
			} finally {
				if (skipGen === gen) skipping = false;
			}
		})();
	}

	function stop() {
		const hadActivity = screen !== null || checker !== null || exitListenersOn || skipping;
		if (!hadActivity) return;
		skipping = false;
		cancelGen += 1;
		stopChecker();
		removeExitListeners();
		screen = null;
		emit();
	}

	return {
		get screen() {
			return screen;
		},
		get signs() {
			return signs;
		},
		get cameraOn() {
			return isCameraOn();
		},
		get downloading() {
			return checker?.downloading?.() ?? false;
		},
		get stream() {
			return isCameraOn() && checker ? checker.stream : null;
		},
		get live() {
			return live;
		},
		get cue() {
			return cue;
		},
		begin,
		allow,
		startTry,
		tryAgain,
		next,
		skip,
		stop,
		onChange(cb) {
			listeners.add(cb);
			return () => {
				listeners.delete(cb);
			};
		}
	};
}

/** Maps a camera-run outcome to its engine transition; the only place that knows the engine's camera event shapes. */
export function afterOutcome(plan: Plan, state: RunState, o: CameraOutcome, now: string): RunState {
	if (o.t === 'passed') {
		// The engine gives a pass to the item's next open sign, so only a sign of this item with no pass yet is told to it: a
		// reopened item asks its first sign again (FR-34).
		const step = plan.steps[state.index];
		const asked = step?.kind === 'camera' && step.signs.includes(o.sign);
		const had = state.answers.some((a) => a.step === state.index && a.right && a.sign === o.sign);
		return asked && !had ? advance(plan, state, { t: 'answer', right: true }, now) : state;
	}
	if (o.t === 'missed') return advance(plan, state, { t: 'answer', right: false }, now);
	if (o.t === 'not-passed') return advance(plan, state, { t: 'not-passed' }, now);
	if (o.t === 'skipped') return advance(plan, state, { t: 'skip' }, now);
	return state.phase === 'camera' ? advance(plan, state, { t: 'next' }, now) : state;
}

/** Maps a camera-run outcome to its sign-note event (FR-67). */
export function outcomeNote(o: CameraOutcome): 'first-try-pass' | 'right' | 'missed' | undefined {
	if (o.t === 'passed') return o.tryNo === 1 ? 'first-try-pass' : 'right';
	if (o.t === 'missed') return 'missed';
	return undefined;
}

type ViewArgs = {
	run: CameraRun;
	c: Content;
	plan: Plan;
	state: RunState;
	header: Header;
	l: LangCode;
	n: Numbers;
	onClose: () => void;
};

/** Draws the screen of the active camera-run state, or undefined when no camera screen is showing. */
export function cameraView(a: ViewArgs): CameraView | undefined {
	const v = screenView(a);
	return v && { ...v, live: a.run.live, cue: a.run.cue };
}

function screenView(a: ViewArgs): ScreenView | undefined {
	const s = a.run.screen;
	if (!s) return undefined;
	const { run, header, onClose } = a;

	if (s.kind === 'permission') {
		return {
			screen: 'camera-permission',
			state: { header },
			events: { onClose, onTurnOn: run.allow, onSkip: run.skip }
		};
	}
	if (s.kind === 'loading') {
		return {
			screen: 'checker-loading',
			state: { header, ...(s.failed ? { failed: s.failed } : run.downloading ? { downloading: true } : {}) },
			events: { onClose, onTryAgain: run.tryAgain, onSkip: run.skip }
		};
	}
	if (s.kind === 'problem') {
		return {
			screen: 'camera-problem',
			state: { header, problem: s.problem },
			events: { onClose, onTryAgain: run.tryAgain, onSkip: run.skip }
		};
	}

	const cameraSteps = a.plan.steps.filter((x) => x.kind === 'camera');
	const currentStep = a.plan.steps[a.state.index];
	const pos = currentStep?.kind === 'camera' ? cameraSteps.indexOf(currentStep) : -1;
	const count: Count = { n: pos >= 0 ? pos + 1 : 1, total: Math.max(1, cameraSteps.length) };
	const signOf = (id: SignId) => findSign(a.c, id) as Sign;
	const signId = run.signs[s.at];
	const signData = signOf(signId);
	const sign = { id: signId, word: meaning(signData, a.l) };
	const photoSrc = signData.media?.photo;
	const tip = signData.tip?.[a.l];
	const row: RowSign[] | undefined =
		run.signs.length > 1
			? run.signs.map((id, i) => ({
					id,
					sign: meaning(signOf(id), a.l),
					mark: i < s.at ? 'passed' : i === s.at ? 'now' : 'up-next'
				}))
			: undefined;

	if (s.kind === 'ready') {
		return {
			screen: 'sign-check-ready',
			state: {
				header,
				count,
				sign,
				...(photoSrc ? { photoSrc } : {}),
				tries: { n: s.tryNo, total: a.n.tries.base },
				handsSeen: s.handsSeen,
				stream: run.stream,
				...(row ? { row } : {})
			},
			events: { onClose, onStart: run.startTry, onSkip: run.skip }
		};
	}
	if (s.kind === 'signing' || s.kind === 'nice') {
		return {
			screen: 'signing',
			state: {
				header,
				count,
				sign,
				tries: { n: s.tryNo, total: a.n.tries.base },
				camera: run.cameraOn ? 'on' : 'off',
				stream: run.stream,
				...(s.kind === 'nice' ? { nice: true } : s.cantSee ? { cantSee: s.cantSee } : {}),
				...(row ? { row } : {})
			},
			events: s.kind === 'nice' ? { onClose: run.skip, onSkip: run.skip } : { onClose, onSkip: run.skip }
		};
	}
	if (s.kind === 'passed') {
		return {
			screen: 'sign-passed',
			state: { header, count, sign, camera: run.cameraOn ? 'on' : 'off' },
			events: { onClose, onNext: run.next, onSkip: run.skip }
		};
	}
	if (s.kind === 'missed') {
		if (s.replay) {
			return {
				screen: 'sign-missed',
				state: { header, count, sign, ...(photoSrc ? { photoSrc } : {}), replay: true },
				events: { onClose, onTryAgain: run.tryAgain, onSkip: run.skip }
			};
		}
		return {
			screen: 'sign-missed',
			state: {
				header,
				count,
				sign,
				...(photoSrc ? { photoSrc } : {}),
				tries: { n: s.tryNo ?? a.n.tries.base, total: a.n.tries.base },
				hint: s.hint!,
				stream: run.stream,
				...(tip ? { tip } : {}),
				...(s.only ? { only: s.only } : {})
			},
			events: { onClose, onTryAgain: run.tryAgain, onSkip: run.skip }
		};
	}
	return {
		screen: 'item-not-passed',
		state: { header, count, sign, ...(tip ? { tip } : {}) },
		events: { onClose, onNext: run.next }
	};
}
