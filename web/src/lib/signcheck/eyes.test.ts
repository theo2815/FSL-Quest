import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import type { WorkerIn, WorkerOut } from './tracker.worker.ts';

const worker = {
	postMessage: vi.fn<(message: WorkerIn) => void>(),
	terminate: vi.fn(),
	onmessage: null as ((e: { data: WorkerOut }) => void) | null
};
vi.mock('./load.ts', () => ({ openTrackerWorker: () => worker }));
const { createEyes } = await import('./eyes.ts');

let camera: (() => void) | null;
let now: number;

beforeEach(() => {
	camera = null;
	now = 0;
	worker.postMessage.mockReset();
	const video = {
		play: () => Promise.resolve(),
		pause: () => {},
		requestVideoFrameCallback: (cb: () => void) => ((camera = cb), 1),
		cancelVideoFrameCallback: () => (camera = null)
	};
	vi.stubGlobal('document', { createElement: () => video });
	vi.stubGlobal('createImageBitmap', vi.fn(() => Promise.resolve({ close: () => {} })));
	vi.spyOn(performance, 'now').mockImplementation(() => now);
});
afterEach(() => {
	vi.unstubAllGlobals();
	vi.restoreAllMocks();
});

const settle = () => new Promise((r) => setTimeout(r));
const picture = async (at: number) => {
	now = at;
	camera?.();
	await settle();
};
const answer = async (at: number) => {
	now = at;
	worker.onmessage?.({ data: { type: 'frame', frame: { t: 0, light: 1, hands: [] } } });
	await settle();
};
const sent = () => worker.postMessage.mock.calls.flatMap(([m]) => (m.type === 'frame' ? [m.t] : []));

async function open() {
	const eyes = createEyes({ hand: new Uint8Array(), wasmDir: '' });
	const started = eyes.start({} as MediaStream);
	await settle();
	worker.onmessage?.({ data: { type: 'ready' } });
	await started;
	return eyes;
}

test('NFR-07 eyes: pictures that come while the tracker is busy never queue; the newest goes as soon as it is free, with its own time', async () => {
	await open();
	await picture(33);
	await picture(66);
	await picture(99);
	expect(sent()).toEqual([33]);
	await answer(110);
	expect(sent()).toEqual([33, 99]);
	// Nothing newer came: the same picture is not checked twice.
	await answer(120);
	expect(sent()).toEqual([33, 99]);
	await picture(132);
	expect(sent()).toEqual([33, 99, 132]);
});

test('FR-54 eyes: after stop() a waiting picture is not sent', async () => {
	const eyes = await open();
	await picture(33);
	await picture(66);
	eyes.stop();
	await answer(70);
	expect(sent()).toEqual([33]);
	expect(createImageBitmap).toHaveBeenCalledTimes(1);
});
