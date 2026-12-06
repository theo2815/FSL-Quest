import { afterEach, beforeEach, expect, it, vi } from 'vitest';

// The install holder (S2-29b; F-050, FR-121): SCR-42 follows the service worker's offline-progress messages, offers
// "Add to home screen" only when the browser offered it, and listens to nothing but our own worker. The browser's parts
// (the worker container, the window's events) are stand-ins; the holder is loaded again per test, as a page load.
class FakeWorkers extends EventTarget {
	controller = { postMessage: vi.fn() };
	/** A message as the page receives it; from our own worker unless another source is named. */
	say(data: unknown, source: unknown = this.controller) {
		this.dispatchEvent(Object.assign(new Event('message'), { data, source }));
	}
}

let workers: FakeWorkers;
let win: EventTarget;

beforeEach(() => {
	vi.resetModules();
	workers = new FakeWorkers();
	win = new EventTarget();
	vi.stubGlobal('navigator', { serviceWorker: workers });
	vi.stubGlobal('addEventListener', win.addEventListener.bind(win));
	vi.stubGlobal('removeEventListener', win.removeEventListener.bind(win));
});
afterEach(() => vi.unstubAllGlobals());

async function started() {
	const { createInstallHolder } = await import('./install.holder.svelte.ts');
	const h = createInstallHolder();
	h.start();
	return h;
}
const progress = (done: number, total: number, stopped = false) => ({ type: 'offline-progress', done, total, stopped });

it('the install state follows the worker\'s offline-progress messages', async () => {
	const h = await started();
	expect(workers.controller.postMessage).toHaveBeenCalledWith({ type: 'offline-status' });
	expect(h.state).toBeNull();
	workers.say(progress(1, 4));
	expect(h.state).toEqual({ status: 'downloading', done: 1, total: 4 });
	expect(h.open).toBe(true);
	workers.say(progress(3, 4));
	expect(h.state).toEqual({ status: 'downloading', done: 3, total: 4 });
});

it('the sheet is ready when done equals total and none failed', async () => {
	const h = await started();
	workers.say(progress(2, 4));
	workers.say(progress(4, 4));
	expect(h.state).toEqual({ status: 'ready', total: 4 });
	// Open since the download showed; Continue closes it.
	expect(h.open).toBe(true);
	h.events.onContinue();
	expect(h.open).toBe(false);
});

it('the sheet says stopped when the worker reports stopped, and Try again sends offline-retry', async () => {
	const h = await started();
	workers.say(progress(1, 4, true));
	expect(h.state).toEqual({ status: 'stopped' });
	expect(h.open).toBe(true);
	h.events.onTryAgain();
	expect(workers.controller.postMessage).toHaveBeenLastCalledWith({ type: 'offline-retry' });
});

it('Add to home screen is offered only after the browser sent beforeinstallprompt', async () => {
	const h = await started();
	workers.say(progress(1, 4));
	expect(h.events.onAdd).toBeUndefined();
	const prompt = vi.fn(() => Promise.resolve());
	const offer = Object.assign(new Event('beforeinstallprompt', { cancelable: true }), { prompt });
	win.dispatchEvent(offer);
	expect(offer.defaultPrevented).toBe(true); // kept for the button, not shown by the browser on its own
	expect(h.events.onAdd).toBeTypeOf('function');
	h.events.onAdd?.();
	expect(prompt).toHaveBeenCalledOnce();
	// The browser's prompt is used once.
	expect(h.events.onAdd).toBeUndefined();
});

it('Not now closes the sheet for this page load', async () => {
	const h = await started();
	workers.say(progress(1, 4));
	h.events.onNotNow();
	expect(h.open).toBe(false);
	workers.say(progress(2, 4, true));
	expect(h.open).toBe(false);
	// Back on Home in the same page load: still closed.
	const { createInstallHolder } = await import('./install.holder.svelte.ts');
	const again = createInstallHolder();
	again.start();
	workers.say(progress(2, 4));
	expect(again.open).toBe(false);
});

it('a message that does not come from our worker is ignored', async () => {
	const h = await started();
	workers.say(progress(1, 4), { postMessage: vi.fn() });
	workers.say(progress(1, 4), null);
	workers.say({ type: 'offline-progress', done: '1', total: 4, stopped: false });
	workers.say({ type: 'other', done: 1, total: 4, stopped: false });
	expect(h.state).toBeNull();
	expect(h.open).toBe(false);
});

it('the install sheet waits while the warning is open', async () => {
	const { createInstallHolder } = await import('./install.holder.svelte.ts');
	// Home hands in the browser warning's open (account/browserwarning.holder.svelte.ts).
	let warning = true;
	const h = createInstallHolder({ blocked: () => warning });
	h.start();
	workers.say(progress(1, 4));
	expect(h.open).toBe(false);
	warning = false;
	expect(h.open).toBe(true);
});
