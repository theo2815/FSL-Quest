import { CheckerError, type CheckerFailure } from './signchecker.ts';
import { note } from './trail.ts';

// The one object that opens and ends the camera (FR-54, F-280): only it calls getUserMedia and stops the tracks.
// The stream stays in memory; nothing here stores, logs or sends a frame (FR-42). It ends the camera on stop(), on
// pagehide, when a track ends, and when the camera permission is taken back: the S3-01 trial (Result 14) ended the
// track from its own permission handler, so a revoke is not left to the browser.
// isOn is what the camera marks say: true from the moment the browser may open the camera, so before the stream is here,
// until the camera ends or could not open. isAsking is true while the browser's question may still be open. onChange calls
// back at each change of either.
export type Camera = { open(): Promise<MediaStream>; readonly stream: MediaStream | null; stop(): void; isOn: () => boolean; isAsking: () => boolean; onChange: (cb: () => void) => () => void };

export function failureOf(error: unknown): CheckerFailure {
	const name = error instanceof Error ? error.name : '';
	if (name === 'NotAllowedError') return 'refused';
	if (name === 'NotFoundError' || name === 'OverconstrainedError') return 'missing';
	return 'in-use';
}

// How long Chrome's own banner on Android may wait for an answer (10.6 s measured: Android 17, Chrome 145), and a little more.
const PHONE_ASKS_MS = 12_000;

async function cameraPermission(): Promise<PermissionStatus | null> {
	try {
		return await navigator.permissions.query({ name: 'camera' });
	} catch {
		return null; // a browser without the name 'camera' counts as prompt
	}
}

export function createCamera(): Camera {
	let stream: MediaStream | null = null;
	let permission: PermissionStatus | null = null;
	// Counts stop() calls, so an open still waiting on the browser knows it was stopped meanwhile.
	let stops = 0;
	let on = false;
	let asking = false;
	const listeners = new Set<() => void>();

	const set = (nextOn: boolean, nextAsking: boolean) => {
		if (on === nextOn && asking === nextAsking) return;
		on = nextOn;
		asking = nextAsking;
		for (const cb of [...listeners]) cb();
	};

	// Any change away from granted (revoked to prompt, or denied) ends the camera; prompt to granted does not.
	const onPermission = () => {
		if (permission?.state === 'granted') return;
		note(`camera permission turned ${permission?.state}`);
		stop();
	};

	// The event is there when the camera ends by itself: a hidden page or a track that ended.
	function stop(by?: Event) {
		if (by) note(`camera ended by itself, ${by.type}`);
		stops++;
		window.removeEventListener('pagehide', stop);
		permission?.removeEventListener('change', onPermission);
		permission = null;
		const live = stream;
		if (!live) return set(false, false);
		stream = null;
		for (const track of live.getTracks()) {
			track.removeEventListener('ended', stop);
			track.stop();
			// track.stop() fires no 'ended': say it, so a picture on screen clears when the camera ends itself (live-picture).
			track.dispatchEvent(new Event('ended'));
		}
		set(false, false);
	}

	async function open(): Promise<MediaStream> {
		if (stream) return stream;
		const asked = stops;
		// Listening from the start also catches a page hidden while the browser is still asking.
		window.addEventListener('pagehide', stop);
		try {
			// No camera words at all: an app's built-in browser, or a page that is not secure. No camera to plug in helps there.
			if (!navigator.mediaDevices) {
				note(`the browser gives this page no camera, secure page: ${window.isSecureContext}`);
				throw new CheckerError('too-old');
			}
			const now = await cameraPermission();
			note(`camera asked, permission ${now?.state ?? 'not told'}`);
			// A denied permission is never asked again from code (SR-12).
			if (now?.state === 'denied') throw new CheckerError('blocked');
			let opened: MediaStream;
			// While the browser's question is open the camera is not. A browser that cannot tell us counts as both: the camera
			// may be open, and so may the question, until it answers.
			const answered = () => {
				if (stops === asked) set(now?.state === 'granted', false);
			};
			if (now?.state === 'prompt') now.addEventListener('change', answered);
			// Android has a camera question of its own: Chrome says granted for the site while the phone still asks. That question
			// takes the page's focus, so a page that has it after a while waits for a camera that hangs, not for a person.
			const phoneMayAsk = now?.state === 'granted' && /Android/.test(navigator.userAgent);
			if (stops === asked) set(now?.state !== 'prompt', now?.state !== 'granted' || phoneMayAsk);
			const phoneAsks = phoneMayAsk ? setInterval(() => stops === asked && document.hasFocus() && set(true, false), PHONE_ASKS_MS) : undefined;
			try {
				opened = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } }, audio: false });
			} catch (e) {
				note('camera did not open', e);
				throw new CheckerError(failureOf(e));
			} finally {
				now?.removeEventListener('change', answered);
				clearInterval(phoneAsks);
			}
			if (stream || stops !== asked) {
				// Two opens raced, or stop() came while the browser was asking: the camera never stays on behind a stop.
				for (const track of opened.getTracks()) track.stop();
				if (stream) return stream;
				throw new CheckerError('stopped');
			}
			stream = opened;
			note('camera open');
			set(true, false);
			permission = now;
			permission?.addEventListener('change', onPermission);
			for (const track of opened.getVideoTracks()) track.addEventListener('ended', stop);
			return opened;
		} catch (e) {
			// After a stop() all of this is done already, and a newer open may own it.
			if (!stream && stops === asked) {
				window.removeEventListener('pagehide', stop);
				set(false, false);
			}
			throw e;
		}
	}

	return {
		open,
		stop: () => stop(),
		get stream() {
			return stream;
		},
		isOn: () => on,
		isAsking: () => asking,
		onChange(cb) {
			listeners.add(cb);
			return () => void listeners.delete(cb);
		}
	};
}
