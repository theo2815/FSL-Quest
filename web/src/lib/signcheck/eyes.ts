import type { HandFrame } from './judge.ts';
export type { HandFrame };
import { openTrackerWorker, type ModelBundle } from './load.ts';
import type { WorkerIn, WorkerOut } from './tracker.worker.ts';
import { note } from './trail.ts';

// The eyes turn the camera's picture into hand points: each video frame goes to the tracker worker as a bitmap and
// comes back as numbers only (FR-42). They never stop the camera's tracks: the camera owns them (S3-15d).
export type Eyes = { start(stream: MediaStream): Promise<void>; onFrame(cb: (f: HandFrame) => void): () => void; stop(): void };

// Frames the tracker handed over to the callbacks since the page loaded, of every eyes: a number only, no frame kept.
// A probe reads it twice and divides by the time between, for frames a second (LH-9, NFR-07).
let handed = 0;
export const framesHanded = () => handed;

export function createEyes(models: Pick<ModelBundle, 'hand' | 'wasmDir'>): Eyes {
	const callbacks = new Set<(f: HandFrame) => void>();
	let video: HTMLVideoElement | null = null;
	let worker: ReturnType<typeof openTrackerWorker> | null = null;
	let handle = 0;
	let busy = false;
	// When the newest picture not yet sent came, or 0: it goes as soon as the worker is free, not one camera picture later.
	let waiting = 0;
	let stopped = false;
	// The first picture's answer and the first picture that failed are noted, once each.
	const noted = new Set<string>();
	const noteOnce = (step: string, error?: unknown) => {
		if (noted.has(step)) return;
		noted.add(step);
		note(step, error);
	};
	let pending: ((e: Error) => void) | null = null;

	const send = (message: WorkerIn, transfer: Transferable[] = []) => worker?.postMessage(message, transfer);

	// One frame at a time, always the newest: while the worker is busy only the time is noted, no picture is kept (NFR-07).
	function next() {
		if (stopped || !video) return;
		handle = video.requestVideoFrameCallback(() => {
			next();
			waiting = performance.now();
			grab();
		});
	}

	function grab() {
		if (busy || !waiting || stopped || !video) return;
		const t = waiting;
		busy = true;
		waiting = 0;
		createImageBitmap(video).then(
			(bitmap) => (stopped ? bitmap.close() : send({ type: 'frame', bitmap, t }, [bitmap])),
			(e) => {
				busy = false;
				noteOnce('a camera picture could not be read', e);
			}
		);
	}

	return {
		async start(stream) {
			// A stop() that came first (a skip while the camera prompt was open) wins: no worker is opened.
			if (stopped) throw new Error('stopped');
			video = document.createElement('video');
			if (!('requestVideoFrameCallback' in video)) throw new Error('too-old');
			video.muted = true;
			video.playsInline = true;
			video.srcObject = stream;
			await video.play();
			note('camera picture plays');
			if (stopped) throw new Error('stopped');
			const w = (worker = openTrackerWorker());
			await new Promise<void>((resolve, reject) => {
				pending = reject;
				w.onerror = (e) => {
					noteOnce('hand finder file did not run', e.message);
					reject(new Error('load'));
				};
				w.onmessage = ({ data }: MessageEvent<WorkerOut>) => {
					if (data.type === 'ready') {
						note('hand finder ready');
						return resolve();
					}
					busy = false;
					grab();
					if (data.type === 'error') {
						noteOnce('hand finder failed', data.detail);
						reject(new Error(data.reason));
					} else {
						noteOnce('first picture checked');
						handed++;
						callbacks.forEach((cb) => cb(data.frame));
					}
				};
				send({ type: 'init', wasmDir: models.wasmDir, hand: models.hand });
			});
			pending = null;
			next();
		},
		onFrame(cb) {
			callbacks.add(cb);
			return () => void callbacks.delete(cb);
		},
		stop() {
			if (stopped) return;
			stopped = true;
			if (video) {
				video.cancelVideoFrameCallback(handle);
				video.pause();
				video.srcObject = null;
			}
			send({ type: 'close' });
			worker?.terminate();
			pending?.(new Error('stopped'));
			pending = null;
		}
	};
}
