// The real checker of the website (S3-18b): the camera, the eyes and the judge behind the one SignChecker plug (AR-4).
// A frame lives only in the local array of one tryOnce and is dropped when it returns: nothing is stored, logged or
// sent (FR-42). The ten-second load limit is the camera-run helper's (S3-12a), not this file's.
import type { Numbers } from '#lib/core/numbers.ts';
import numbersJson from '#shared/rules/numbers.json';
import { createCamera } from './camera.ts';
import { createEyes } from './eyes.ts';
import { judge, type HandFrame } from './judge.ts';
import { loadModels, type CheckerFile } from './load.ts';
import { CheckerError, type CheckerFailure, type CheckerState, type SignChecker } from './signchecker.ts';

export type WebCheckerParts = {
	createCamera?: typeof createCamera;
	createEyes?: typeof createEyes;
	loadModels?: typeof loadModels;
	wait?: (ms: number) => Promise<void>;
	numbers?: Numbers['signCheck'];
};

const EYES_FAILURES: ReadonlySet<string> = new Set<CheckerFailure>(['too-old', 'stopped']);

export function createWebChecker(parts: WebCheckerParts = {}): SignChecker {
	const camera = (parts.createCamera ?? createCamera)();
	const load = parts.loadModels ?? loadModels;
	const makeEyes = parts.createEyes ?? createEyes;
	const wait = parts.wait ?? ((ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms)));
	const n = parts.numbers ?? (numbersJson as Numbers).signCheck;
	const listeners = new Set<(s: CheckerState) => void>();
	let state: CheckerState = 'loading';
	let file: CheckerFile | null = null;
	let eyes: ReturnType<typeof createEyes> | null = null;
	let dropFrames: (() => void) | null = null;
	let collecting: HandFrame[] | null = null;
	// Counts stop() calls, so a start or a try still waiting knows it was stopped meanwhile.
	let stops = 0;

	const setState = (next: CheckerState) => {
		if (state === next) return;
		state = next;
		for (const cb of [...listeners]) cb(next);
	};

	function stop() {
		stops++;
		dropFrames?.();
		dropFrames = null;
		eyes?.stop();
		eyes = null;
		camera.stop();
		file = null;
		collecting = null;
		setState('loading');
	}

	async function start(): Promise<void> {
		setState('loading');
		const asked = stops;
		const stopped = () => {
			if (stops === asked) return;
			throw new CheckerError('stopped');
		};
		try {
			const stream = await camera.open();
			stopped();
			let bundle;
			try {
				bundle = await load();
			} catch {
				throw new CheckerError('load');
			}
			stopped();
			if (bundle.checker?.version !== 1 || typeof bundle.checker.signs !== 'object' || bundle.checker.signs === null) throw new CheckerError('load');
			const e = (eyes = makeEyes(bundle));
			dropFrames = e.onFrame((f) => {
				collecting?.push(f);
				setState(f.hands.length > 0 ? 'hands-seen' : 'ready');
			});
			try {
				await e.start(stream);
			} catch (err) {
				const reason = err instanceof Error ? err.message : '';
				throw new CheckerError(EYES_FAILURES.has(reason) ? (reason as CheckerFailure) : 'load');
			}
			stopped();
			file = bundle.checker;
			setState('ready');
		} catch (err) {
			// A failure stops what was started; a stop() that came meanwhile already did.
			if (stops === asked) stop();
			throw err instanceof CheckerError ? err : new CheckerError('load');
		}
	}

	return {
		get state() {
			return state;
		},
		get stream() {
			return camera.stream;
		},
		onState(cb) {
			listeners.add(cb);
			return () => void listeners.delete(cb);
		},
		start,
		async tryOnce(sign, windowMs) {
			const entry = file && Object.hasOwn(file.signs, sign) ? file.signs[sign] : undefined;
			if (!file || !entry) throw new CheckerError('load');
			const signs = file.signs;
			const asked = stops;
			const frames: HandFrame[] = [];
			collecting = frames;
			try {
				await wait(windowMs);
			} finally {
				if (collecting === frames) collecting = null;
			}
			if (stops !== asked) throw new CheckerError('stopped');
			try {
				return judge(entry, frames, n, signs);
			} catch {
				throw new CheckerError('load'); // a look-alike with no entry: a broken checker file
			}
		},
		stop
	};
}
