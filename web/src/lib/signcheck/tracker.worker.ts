import './guard-install.ts';
import { FilesetResolver, HandLandmarker } from '@mediapipe/tasks-vision';
import { ownAddress } from './guard.ts';
import type { HandFrame } from './judge.ts';

// The guard above is imported first, so it is in place before the library runs (F-290). A frame stays in this worker's
// memory: only the numbers { t, light, aspect, hands } go back to the page, nothing is stored or logged (FR-42).
export type WorkerIn = { type: 'init'; wasmDir: string; hand: Uint8Array } | { type: 'frame'; bitmap: ImageBitmap; t: number } | { type: 'close' };
export type WorkerOut = { type: 'ready' } | { type: 'frame'; frame: HandFrame } | { type: 'error'; reason: 'load' | 'too-old'; detail: string };

type Scope = { postMessage(message: WorkerOut): void; onmessage: ((event: MessageEvent<WorkerIn>) => void) | null };
const scope = self as unknown as Scope;

let tracker: HandLandmarker | null = null;
let small: OffscreenCanvasRenderingContext2D | null = null;

async function init(wasmDir: string, hand: Uint8Array) {
	if (typeof WebAssembly === 'undefined' || typeof OffscreenCanvas === 'undefined') return scope.postMessage({ type: 'error', reason: 'too-old', detail: 'no WebAssembly or OffscreenCanvas' });
	// The library import()s from this folder, which the guard cannot see: only our own origin is let through.
	if (!ownAddress(wasmDir, self.location.href, self.location.origin)) return scope.postMessage({ type: 'error', reason: 'load', detail: 'not our own address' });
	// Our own canvas: without one the library goes by the browser's name, and for Chrome or Firefox on an iPhone it asks the
	// page for a canvas, which a worker has not (phone-camera-web).
	const canvas = new OffscreenCanvas(1, 1);
	// Asked after the library, so it opens the context with its own settings.
	const hasWebGL = () => !!(canvas.getContext('webgl2') ?? canvas.getContext('webgl'));
	try {
		// true: the module worker loads vision_wasm_module_internal.js (S3-01 Result 8). Options from S3-01 Result 5.
		const fileset = await FilesetResolver.forVisionTasks(wasmDir, true);
		tracker = await HandLandmarker.createFromOptions(fileset, { canvas, baseOptions: { modelAssetBuffer: hand }, runningMode: 'VIDEO', numHands: 1 });
		// With no WebGL the library starts all the same, and then fails at every picture.
		if (!hasWebGL()) throw new Error('no WebGL in a worker');
		scope.postMessage({ type: 'ready' });
	} catch (e) {
		scope.postMessage({ type: 'error', reason: e instanceof WebAssembly.CompileError || !hasWebGL() ? 'too-old' : 'load', detail: String(e) });
	}
}

// The mean brightness 0 to 1 of the frame, read from a 16 by 16 copy.
function lightOf(bitmap: ImageBitmap): number {
	small ??= new OffscreenCanvas(16, 16).getContext('2d', { willReadFrequently: true });
	if (!small) return 0;
	small.drawImage(bitmap, 0, 0, 16, 16);
	const px = small.getImageData(0, 0, 16, 16).data;
	let sum = 0;
	for (let i = 0; i < px.length; i += 4) sum += 0.299 * px[i] + 0.587 * px[i + 1] + 0.114 * px[i + 2];
	return sum / (px.length / 4) / 255;
}

function frame(bitmap: ImageBitmap, t: number) {
	try {
		if (!tracker) return;
		const light = lightOf(bitmap);
		const result = tracker.detectForVideo(bitmap, t);
		const hands = result.landmarks.map((points, i) => ({
			side: (result.handedness[i]?.[0]?.categoryName ?? '').toLowerCase() as 'left' | 'right',
			points: points.map((p): [number, number, number] => [p.x, p.y, p.z])
		}));
		// The picture's shape: the points are shares of its width and height, so the judge needs it (FR-49).
		scope.postMessage({ type: 'frame', frame: { t, light, aspect: bitmap.width / bitmap.height, hands } });
	} catch (e) {
		scope.postMessage({ type: 'error', reason: 'load', detail: String(e) });
	} finally {
		bitmap.close();
	}
}

scope.onmessage = ({ data }) => {
	if (data.type === 'init') void init(data.wasmDir, data.hand);
	else if (data.type === 'frame') frame(data.bitmap, data.t);
	else {
		tracker?.close();
		tracker = null;
	}
};
