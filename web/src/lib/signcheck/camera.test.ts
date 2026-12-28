import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createCamera } from './camera.ts';
import { CheckerError, type CheckerFailure } from './signchecker.ts';
import { beginTrail, trail } from './trail.ts';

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

	it('NFR-35 camera: a browser that gives a page no camera at all is too-old, never a camera to plug in', async () => {
		vi.stubGlobal('navigator', { permissions: { query } });
		await expect(createCamera().open()).rejects.toSatisfy(failure('too-old'));
	});

	it('NFR-35 camera: what the browser said and why the camera ended are kept as steps', async () => {
		beginTrail();
		const camera = createCamera();
		await camera.open();
		current.tracks[0].dispatchEvent(new Event('ended'));
		failWith('NotReadableError');
		await expect(camera.open()).rejects.toSatisfy(failure('in-use'));
		expect(trail().map((line) => line.replace(/^\S+ s /, ''))).toEqual([
			'camera asked, permission prompt',
			'camera open',
			'camera ended by itself, ended',
			'camera asked, permission prompt',
			'camera did not open: NotReadableError NotReadableError'
		]);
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

	it('FR-54 camera: isOn is true from the moment the browser may open the camera until it ends, and each change is told', async () => {
		const camera = createCamera();
		const told: boolean[] = [];
		camera.onChange(() => told.push(camera.isOn()));
		let answer!: (s: MediaStream) => void;
		getUserMedia.mockReturnValue(new Promise<MediaStream>((done) => (answer = done)));
		const opening = camera.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
		expect(camera.isOn()).toBe(false); // the question is still open
		status.state = 'granted';
		status.dispatchEvent(new Event('change'));
		expect(camera.isOn()).toBe(true); // before the stream is here
		answer(current.stream);
		await opening;
		current.tracks[0].dispatchEvent(new Event('ended'));
		expect(camera.isOn()).toBe(false);
		expect(told).toEqual([false, true, false]); // the question opens, the camera may open, the camera ended
	});

	it('FR-45 camera: asking is true only while the browser asks its question, and each change is told', async () => {
		for (const [state, cannotTell] of [['prompt', false], ['prompt', true]] as const) {
			status.state = state;
			if (cannotTell) query.mockRejectedValueOnce(new TypeError('camera'));
			let answer!: (s: MediaStream) => void;
			getUserMedia.mockClear().mockReturnValueOnce(new Promise<MediaStream>((done) => (answer = done)));
			const camera = createCamera();
			const told: boolean[] = [];
			camera.onChange(() => told.push(camera.isAsking()));
			expect(camera.isAsking()).toBe(false);
			const opening = camera.open();
			await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
			expect(camera.isAsking()).toBe(true);
			expect(told.at(-1)).toBe(true);
			if (!cannotTell) {
				status.state = 'granted';
				status.dispatchEvent(new Event('change'));
				expect(camera.isAsking()).toBe(false); // answered, before the stream is here
			}
			answer(current.stream);
			await opening;
			expect(camera.isAsking()).toBe(false);
			expect(told.at(-1)).toBe(false);
		}
	});

	it('FR-45 camera: nothing is asked when the camera is allowed already, and a refusal or a stop ends the asking', async () => {
		status.state = 'granted';
		getUserMedia.mockReturnValueOnce(new Promise(() => {}));
		const allowed = createCamera();
		void allowed.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
		expect(allowed.isAsking()).toBe(false);

		status.state = 'prompt';
		failWith('NotAllowedError');
		const refused = createCamera();
		await expect(refused.open()).rejects.toSatisfy(failure('refused'));
		expect(refused.isAsking()).toBe(false);

		getUserMedia.mockClear().mockReturnValueOnce(new Promise(() => {}));
		const stopped = createCamera();
		void stopped.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
		expect(stopped.isAsking()).toBe(true);
		stopped.stop();
		expect(stopped.isAsking()).toBe(false);
	});

	it("FR-45 camera: on Android an allowed site may still wait for the phone's own camera question, so asking is true until the browser answers", async () => {
		vi.stubGlobal('navigator', { mediaDevices: { getUserMedia }, permissions: { query }, userAgent: 'Mozilla/5.0 (Linux; Android 10; K) Chrome/145.0.0.0 Mobile Safari/537.36' });
		status.state = 'granted';
		let refuse!: (e: Error) => void;
		getUserMedia.mockReturnValueOnce(new Promise<MediaStream>((_, no) => (refuse = no)));
		const camera = createCamera();
		const opening = camera.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
		expect(camera.isAsking()).toBe(true);
		expect(camera.isOn()).toBe(true); // it may be open: the page cannot tell
		refuse(Object.assign(new Error('Permission denied'), { name: 'NotAllowedError' }));
		await expect(opening).rejects.toSatisfy(failure('refused'));
		expect(camera.isAsking()).toBe(false);
	});

	it("FR-45 camera: on Android a camera that never answers ends the asking after a while, but never while the phone's question covers the page", async () => {
		vi.useFakeTimers();
		try {
			let focus = false;
			vi.stubGlobal('document', { hasFocus: () => focus });
			vi.stubGlobal('navigator', { mediaDevices: { getUserMedia }, permissions: { query }, userAgent: 'Mozilla/5.0 (Linux; Android 10; K) Chrome/145.0.0.0 Mobile Safari/537.36' });
			status.state = 'granted';
			getUserMedia.mockReturnValueOnce(new Promise(() => {}));
			const camera = createCamera();
			void camera.open();
			await vi.advanceTimersByTimeAsync(60_000);
			expect(camera.isAsking()).toBe(true);
			focus = true;
			await vi.advanceTimersByTimeAsync(12_000);
			expect(camera.isAsking()).toBe(false);
			expect(camera.isOn()).toBe(true);
		} finally {
			vi.useRealTimers();
		}
	});

	it('FR-45 camera: a refused open that was stopped before never ends the asking of a newer one', async () => {
		let refuse!: (e: Error) => void;
		getUserMedia.mockReturnValueOnce(new Promise<MediaStream>((_, no) => (refuse = no))).mockReturnValueOnce(new Promise(() => {}));
		const camera = createCamera();
		const first = camera.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalledTimes(1));
		camera.stop();
		void camera.open();
		await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalledTimes(2));
		refuse(Object.assign(new Error('NotAllowedError'), { name: 'NotAllowedError' }));
		await expect(first).rejects.toSatisfy(failure('refused'));
		expect(camera.isAsking()).toBe(true);
	});

	it('FR-54 camera: isOn is true at once when the camera is allowed already or the browser cannot tell, and false when it does not open', async () => {
		for (const known of [true, false]) {
			if (known) query.mockResolvedValueOnce(Object.assign(new EventTarget(), { state: 'granted' }));
			else query.mockRejectedValueOnce(new TypeError('camera'));
			let refuse!: (e: Error) => void;
			getUserMedia.mockClear().mockReturnValueOnce(new Promise<MediaStream>((_, no) => (refuse = no)));
			const camera = createCamera();
			const opening = camera.open();
			await vi.waitFor(() => expect(getUserMedia).toHaveBeenCalled());
			expect(camera.isOn()).toBe(true);
			refuse(Object.assign(new Error('NotReadableError'), { name: 'NotReadableError' }));
			await expect(opening).rejects.toSatisfy(failure('in-use'));
			expect(camera.isOn()).toBe(false);
		}
	});

	it('camera: an error with no known name is in-use', async () => {
		failWith('SomethingNewError');
		await expect(createCamera().open()).rejects.toSatisfy(failure('in-use'));
	});
});
