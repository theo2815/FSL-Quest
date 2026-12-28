// The Sign Check test page's holder (sign-check-test-page): one tap on a letter runs one try of the lesson's own checker,
// with the lesson's try window and load limit, and the camera stays on between letters. It writes the counts of
// counts.ts and nothing else: no lesson, star, badge or study count. In dev and study builds only (test-page.ts).
import type { SignId } from '#lib/core/ids.ts';
import type { Numbers } from '#lib/core/numbers.ts';
import { CheckerError, loadLimit, note, trail, type CheckerFailure, type LiveCue, type LiveFeed, type SignChecker, type SignCheckerFactory } from '#lib/signcheck/index.ts';
import { addTry, EMPTY, loadCounts, reportText, saveCounts, type Counts, type Why } from './counts.ts';
import { outcomeOf, type Outcome } from './outcome.ts';
import type { SignCheckTestEvents, SignCheckTestState } from './SignCheckTestScreen.state.ts';

export type SignCheckTestDeps = {
	checker: SignCheckerFactory;
	numbers: Numbers;
	/** The letters the camera checks, in order. */
	signs: readonly SignId[];
	/** Every letter, also the ones with no camera step: what a wrong try may really have been. */
	letters: readonly SignId[];
	/** A letter's name in the page's language, and its photo. */
	sign: (id: SignId) => { name: string; photoSrc?: string };
	/** The checker file of this build, in words: "version 3 (<the hash in its address>)". */
	file: string;
	/** The browser's own name for itself, for the copied text only. */
	browser: string;
	storage: Pick<Storage, 'getItem' | 'setItem'>;
	/** Milliseconds that only go up (performance.now). */
	now: () => number;
	copy: (text: string) => Promise<void>;
	back: () => void;
};
export type SignCheckTestHolder = { readonly view: SignCheckTestState; readonly events: SignCheckTestEvents; stop(by: string): void };

const NO_CUE: LiveCue = { say: null, seen: false, corner: 'right' };

export function createSignCheckTestHolder(d: SignCheckTestDeps): SignCheckTestHolder {
	let phase = $state<SignCheckTestState['phase']>('idle');
	let asked = $state(d.signs[0]);
	let why = $state<Why | null>(null);
	let outcome = $state<Outcome | null>(null);
	let failure = $state<CheckerFailure | null>(null);
	let wrong = $state(false);
	let signed = $state<SignId | null>(null);
	let counts = $state.raw<Counts>(loadCounts(d.storage));
	let copied = $state<SignCheckTestState['copied']>(null);
	let clearing = $state(false);
	let cameraOn = $state(false);
	let stream = $state.raw<MediaStream | null>(null);
	let feed = $state.raw<LiveFeed | null>(null);
	let cue = $state.raw<LiveCue>(NO_CUE);

	let checker: SignChecker | null = null;
	let opening: Promise<void> | null = null;
	let ready = false;
	let offCamera: (() => void) | undefined;
	// The try on screen. A new tap, a stop or a failure moves it on: an older try's answer is then neither shown nor counted.
	let run = 0;
	let frames = { count: 0, first: 0, last: 0, aspect: 1 };

	const busy = () => phase === 'opening' || phase === 'trying';
	const changed = () => {
		copied = null;
		clearing = false;
	};

	function drawCamera() {
		cameraOn = checker?.cameraOn?.() ?? ready;
		stream = cameraOn ? (checker?.stream ?? null) : null;
		// The camera ended by itself (unplugged, the permission taken back).
		if (ready && !cameraOn) fail('stopped');
	}

	function close() {
		run++;
		offCamera?.();
		offCamera = undefined;
		const was = checker;
		checker = null;
		opening = null;
		ready = false;
		feed = null; // stop() closes the feed itself
		cue = NO_CUE;
		was?.stop();
		drawCamera();
	}

	function fail(f: CheckerFailure) {
		close();
		failure = f;
		phase = 'problem';
	}

	/** by: what turned the camera off, for the copied text. */
	function stop(by: string) {
		if (checker) note(`turned off: ${by}`);
		close();
		if (busy()) phase = 'idle';
	}

	async function open() {
		const mine = (checker = d.checker());
		offCamera = mine.onCamera?.(drawCamera);
		const endLimit = loadLimit(mine, d.numbers.signCheck, () => {
			if (checker !== mine) return;
			note('the time limit ended it');
			fail('load');
		});
		try {
			await mine.start();
		} finally {
			endLimit();
		}
		if (checker !== mine) throw new CheckerError('stopped');
		const live = mine.openLive();
		live.onCue((next) => (cue = next));
		live.onFrame((f) => {
			const t = d.now();
			if (frames.count++ === 0) frames.first = t;
			frames.last = t;
			frames.aspect = f.aspect;
		});
		// A dropped try runs on inside the checker until its window ends: the drawing shows only the try on screen.
		feed = { ...live, onFrame: (cb) => live.onFrame((f) => cb(phase === 'trying' ? f : { ...f, matching: false, ring: 0, trail: undefined })) };
		ready = true;
		drawCamera();
	}

	// The camera's own picture size, turned the way its frames came: a phone held upright may still report it lying down.
	function pictureSize(): Counts['size'] {
		const s = checker?.stream?.getVideoTracks()[0]?.getSettings();
		if (!s?.width || !s.height) return null;
		const [long, short] = [Math.max(s.width, s.height), Math.min(s.width, s.height)];
		return frames.aspect < 1 ? [short, long] : [long, short];
	}

	async function runTry(id: SignId) {
		const mine = ++run;
		changed();
		asked = id;
		why = null;
		outcome = null;
		failure = null;
		// A wrong try is of another letter than the asked one.
		if (wrong && signed === id) signed = null;
		const really = wrong ? signed : id;
		try {
			if (!ready) {
				phase = 'opening';
				await (opening ??= open());
				if (mine !== run) return;
			}
			phase = 'trying';
			frames = { count: 0, first: 0, last: 0, aspect: 1 };
			const answer = await checker!.tryOnce(id, d.numbers.signCheck.tryWindowSeconds * 1000);
			if (mine !== run) return;
			why = answer.kind === 'matched' ? null : answer.kind === 'cant-see' ? answer.reason : answer.hint;
			outcome = outcomeOf(wrong, answer);
			counts = addTry(counts, { asked: id, signed: really, why, file: d.file, frames: frames.count, ms: frames.last - frames.first, size: pictureSize() });
			saveCounts(counts, d.storage);
			phase = 'result';
		} catch (e) {
			if (mine === run) fail(e instanceof CheckerError ? e.failure : 'stopped');
		}
	}

	return {
		get view(): SignCheckTestState {
			return { phase, signs: d.signs, letters: d.letters, asked, sign: d.sign(asked), why, outcome, failure, wrong, signed, counts, copied, clearing, cameraOn, stream, feed, cue };
		},
		events: {
			onBack() {
				stop('Back');
				d.back();
			},
			onPick: (id) => void runTry(id),
			onAgain: () => void runTry(asked),
			onNext: () => void runTry(d.signs[(d.signs.indexOf(asked) + 1) % d.signs.length]),
			onTurnOff: () => stop('the button'),
			// The mark is fixed while its try runs, so a count always belongs to the choice on screen.
			onWrong(on) {
				if (busy()) return;
				changed();
				wrong = on;
			},
			onSigned(id) {
				if (busy()) return;
				changed();
				signed = id;
			},
			onCopy() {
				changed();
				const opening = { browser: d.browser, steps: trail(), problem: phase === 'opening' ? ('none, still opening' as const) : failure };
				d.copy(reportText(counts, d.signs, d.letters, opening)).then(
					() => (copied = 'yes'),
					() => (copied = 'no')
				);
			},
			// Two taps, so one mis-tap never loses the counts.
			onClear() {
				const sure = clearing;
				changed();
				if (!sure) return void (clearing = true);
				counts = EMPTY;
				saveCounts(counts, d.storage);
			}
		},
		stop
	};
}
