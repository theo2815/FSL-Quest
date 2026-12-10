import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createCamera } from './camera.ts';
import { CheckerError, type CheckerFailure } from './signchecker.ts';

// A fake navigator.mediaDevices and fake tracks: no real camera, no frame (FR-42, FR-54, F-280).
class FakeTrack extends EventTarget {
	readyState: 'live' | 'ended' = 'live';
	stop = vi.fn(() => {
		this.readyState = 'ended';
	});
}

function fakeStream(n = 2) {
	const tracks = Array.from({ length: n }, () => new FakeTrack());
	return { tracks, stream: { getTracks: () => tracks, getVideoTracks: () => tracks } as unknown as MediaStream };
}

let getUserMedia: ReturnType<typeof vi.fn>;
let query: ReturnType<typeof vi.fn>;
let status: EventTarget & { state: string };
let current: ReturnType<typeof fakeStream>;

beforeEach(() => {
	current = fakeStream();
	getUserMedia = vi.fn(() => Promise.resolve(current.stream));
	status = Object.assign(new EventTarget(), { state: 'prompt' });
	query = vi.fn(() => Promise.resolve(status));
	vi.stubGlobal('navigator', { mediaDevices: { getUserMedia }, permissions: { query } });
	// Vitest runs in Node, which has no window: a plain event target stands in for it.
	vi.stubGlobal('window', new EventTarget());
});

afterEach(() => vi.unstubAllGlobals());

const failure = (f: CheckerFailure) => (e: unknown) => e instanceof CheckerError && e.failure === f;
const failWith = (name: string) => getUserMedia.mockRejectedValueOnce(Object.assign(new Error(name), { name }));

describe('camera', () => {
	it('camera: open asks for the front camera at 640 by 480 and no sound, and keeps the stream', async () => {
		const camera = createCamera();
		expect(camera.stream).toBeNull();
		expect(await camera.open()).toBe(current.stream);
		expect(getUserMedia).toHaveBeenCalledWith({ video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } }, audio: false });
		expect(camera.stream).toBe(current.stream);
	});

	it('camera: open while open returns the same stream', async () => {
		const camera = createCamera();
		const first = await camera.open();
		expect(await camera.open()).toBe(first);
		expect(getUserMedia).toHaveBeenCalledTimes(1);
	});

	it('camera: stop ends every track and clears the stream', async () => {
		const camera = createCamera();
		await camera.open();
		camera.stop();
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalledTimes(1);
		expect(camera.stream).toBeNull();
	});

	it('camera: live-picture a permission taken back tells each track ended, so a picture on screen clears', async () => {
		status.state = 'granted';
		const camera = createCamera();
		await camera.open();
		const ended = current.tracks.map((track) => {
			const heard = vi.fn();
			track.addEventListener('ended', heard);
			return heard;
		});
		status.state = 'prompt';
		status.dispatchEvent(new Event('change'));
		for (const heard of ended) expect(heard).toHaveBeenCalledTimes(1);
		expect(camera.stream).toBeNull();
	});

	it('camera: stop twice is harmless', async () => {
		const camera = createCamera();
		camera.stop();
		await camera.open();
		camera.stop();
		camera.stop();
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalledTimes(1);
		expect(camera.stream).toBeNull();
	});

	it('camera: a track that ends by itself ends the others and clears the stream', async () => {
		const camera = createCamera();
		await camera.open();
		const [first, second] = current.tracks;
		first.readyState = 'ended';
		first.dispatchEvent(new Event('ended'));
		expect(second.stop).toHaveBeenCalled();
		expect(camera.stream).toBeNull();
	});

	it('camera: pagehide stops the camera', async () => {
		const camera = createCamera();
		await camera.open();
		window.dispatchEvent(new Event('pagehide'));
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalled();
		expect(camera.stream).toBeNull();
		// The listener is gone with the stream: a later pagehide stops nothing more.
		window.dispatchEvent(new Event('pagehide'));
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalledTimes(1);
	});

	it('camera: NotAllowedError is refused', async () => {
		failWith('NotAllowedError');
		await expect(createCamera().open()).rejects.toSatisfy(failure('refused'));
	});

	it('camera: NotFoundError is missing', async () => {
		failWith('NotFoundError');
		await expect(createCamera().open()).rejects.toSatisfy(failure('missing'));
	});

	it('camera: NotReadableError is in-use', async () => {
		failWith('NotReadableError');
		await expect(createCamera().open()).rejects.toSatisfy(failure('in-use'));
	});

	it('camera: a permission already denied is blocked and getUserMedia is not called', async () => {
		query.mockResolvedValueOnce({ state: 'denied' });
		const camera = createCamera();
		await expect(camera.open()).rejects.toSatisfy(failure('blocked'));
		expect(query).toHaveBeenCalledWith({ name: 'camera' });
		expect(getUserMedia).not.toHaveBeenCalled();
		expect(camera.stream).toBeNull();
	});

	it('camera: a stop while the browser is still asking ends the stream that comes after', async () => {
		let answer!: (s: MediaStream) => void;
		getUserMedia.mockReturnValueOnce(new Promise<MediaStream>((done) => (answer = done)));
		const camera = createCamera();
		const opening = camera.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
		camera.stop();
		answer(current.stream);
		await expect(opening).rejects.toSatisfy(failure('stopped'));
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalled();
		expect(camera.stream).toBeNull();
	});

	it('camera: a permission that turns denied stops the camera', async () => {
		const camera = createCamera();
		await camera.open();
		status.state = 'denied';
		status.dispatchEvent(new Event('change'));
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalled();
		expect(camera.stream).toBeNull();
	});

	it('camera: a pagehide while the browser is still asking ends the stream that comes after', async () => {
		let answer!: (s: MediaStream) => void;
		getUserMedia.mockReturnValueOnce(new Promise<MediaStream>((done) => (answer = done)));
		const camera = createCamera();
		const opening = camera.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
		window.dispatchEvent(new Event('pagehide'));
		answer(current.stream);
		await expect(opening).rejects.toSatisfy(failure('stopped'));
		for (const track of current.tracks) expect(track.stop).toHaveBeenCalled();
		expect(camera.stream).toBeNull();
	});

	it('camera: an error with no known name is in-use', async () => {
		failWith('SomethingNewError');
		await expect(createCamera().open()).rejects.toSatisfy(failure('in-use'));
	});
});
