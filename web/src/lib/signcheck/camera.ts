import { CheckerError, type CheckerFailure } from './signchecker.ts';

// The one object that opens and ends the camera (FR-54, F-280): only it calls getUserMedia and stops the tracks.
// The stream stays in memory; nothing here stores, logs or sends a frame (FR-42). No permission watcher: a revoked
// permission ends the track by itself (S3-01 Result 14), and the `ended` listener below then stops the rest.
export type Camera = { open(): Promise<MediaStream>; readonly stream: MediaStream | null; stop(): void };

export function failureOf(error: unknown): CheckerFailure {
	const name = error instanceof Error ? error.name : '';
	if (name === 'NotAllowedError') return 'refused';
	// TypeError: no mediaDevices, as on a page that is not secure.
	if (name === 'NotFoundError' || name === 'OverconstrainedError' || error instanceof TypeError) return 'missing';
	return 'in-use';
}

async function permissionDenied(): Promise<boolean> {
	try {
		return (await navigator.permissions.query({ name: 'camera' })).state === 'denied';
	} catch {
		return false; // a browser without the name 'camera' counts as prompt
	}
}

export function createCamera(): Camera {
	let stream: MediaStream | null = null;
	// Counts stop() calls, so an open still waiting on the browser knows it was stopped meanwhile.
	let stops = 0;

	function stop() {
		stops++;
		const live = stream;
		if (!live) return;
		stream = null;
		window.removeEventListener('pagehide', stop);
		for (const track of live.getTracks()) {
			track.removeEventListener('ended', stop);
			track.stop();
		}
	}

	async function open(): Promise<MediaStream> {
		if (stream) return stream;
		const asked = stops;
		// A denied permission is never asked again from code (SR-12).
		if (await permissionDenied()) throw new CheckerError('blocked');
		let opened: MediaStream;
		try {
			opened = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } }, audio: false });
		} catch (e) {
			throw new CheckerError(failureOf(e));
		}
		if (stream || stops !== asked) {
			// Two opens raced, or stop() came while the browser was asking: the camera never stays on behind a stop.
			for (const track of opened.getTracks()) track.stop();
			if (stream) return stream;
			throw new CheckerError('stopped');
		}
		stream = opened;
		window.addEventListener('pagehide', stop);
		for (const track of opened.getVideoTracks()) track.addEventListener('ended', stop);
		return opened;
	}

	return {
		open,
		stop,
		get stream() {
			return stream;
		}
	};
}
