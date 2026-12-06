// The install holder (S2-29b; F-050, FR-121): SCR-42 follows the service worker's offline-progress messages (S2-29a)
// and offers "Add to home screen" only once the browser sent beforeinstallprompt. Only our own worker is listened to.
import type { InstallEvents, InstallState } from './InstallSheet.state.ts';

/** What the worker reports: files saved so far, of how many, and whether the network went away. */
export type OfflineProgress = { done: number; total: number; stopped: boolean };

const count = (v: unknown): v is number => Number.isInteger(v) && (v as number) >= 0;

/** A message that is not an offline-progress of the right shape is not one. */
function progressOf(data: unknown): OfflineProgress | undefined {
	const m = data as { type?: unknown; done?: unknown; total?: unknown; stopped?: unknown } | null;
	if (m?.type !== 'offline-progress' || !count(m.done) || !count(m.total) || typeof m.stopped !== 'boolean') return undefined;
	return { done: m.done, total: m.total, stopped: m.stopped };
}

/** Asks our worker how far the offline download is and hands each answer on; gives the function that stops listening.
 *  A message counts only when its source is the worker that controls this page. */
export function watchWorker(onProgress: (p: OfflineProgress) => void): () => void {
	const workers = globalThis.navigator?.serviceWorker;
	if (!workers) return () => {};
	const ask = () => workers.controller?.postMessage({ type: 'offline-status' });
	const listen = (e: Event) => {
		const m = e as MessageEvent<unknown>;
		const p = m.source !== null && m.source === workers.controller ? progressOf(m.data) : undefined;
		if (p) onProgress(p);
	};
	workers.addEventListener('message', listen);
	// A first visit has no controller until the new worker claims the page.
	workers.addEventListener('controllerchange', ask);
	ask();
	return () => {
		workers.removeEventListener('message', listen);
		workers.removeEventListener('controllerchange', ask);
	};
}

/** Tells the worker to try the download again. */
export const retryDownload = (): void => globalThis.navigator?.serviceWorker?.controller?.postMessage({ type: 'offline-retry' });

/** The browser's install offer: kept by the page, shown with prompt(), usable once. */
type InstallOffer = Event & { prompt(): Promise<unknown> };

// "Not now" or "Continue" closes the sheet for this page load, also when Home is opened again.
let closedThisLoad = false;

/** blocked: Home hands in whether the browser warning is open; the sheet waits for it (one sheet at a time). */
export function createInstallHolder(d: { blocked?: () => boolean } = {}): {
	readonly state: InstallState | null;
	readonly open: boolean;
	readonly events: InstallEvents;
	start(): () => void;
} {
	let progress = $state<OfflineProgress>();
	let offer = $state.raw<InstallOffer>();
	let closed = $state(closedThisLoad);
	const close = () => (closed = closedThisLoad = true);
	const state = $derived<InstallState | null>(
		!progress
			? null
			: progress.stopped
				? { status: 'stopped' }
				: progress.done >= progress.total
					? { status: 'ready', total: progress.total }
					: { status: 'downloading', done: progress.done, total: progress.total }
	);
	// It opens when there is something to do: a download still running or stopped, or the browser's offer. Once open it
	// stays, so a download that finishes says Ready.
	let wanted = $state(false);
	return {
		get state() {
			return state;
		},
		get open() {
			return wanted && state !== null && !closed && !d.blocked?.();
		},
		get events(): InstallEvents {
			return {
				...(offer
					? {
							onAdd: () => {
								void offer?.prompt();
								offer = undefined;
							}
						}
					: {}),
				onContinue: close,
				onTryAgain: retryDownload,
				onNotNow: close
			};
		},
		start() {
			const keep = (e: Event) => {
				e.preventDefault(); // the button shows the offer, not the browser on its own
				offer = e as InstallOffer;
				wanted = true;
			};
			globalThis.addEventListener?.('beforeinstallprompt', keep);
			const stop = watchWorker((p) => {
				progress = p;
				if (p.stopped || p.done < p.total) wanted = true;
			});
			return () => {
				stop();
				globalThis.removeEventListener?.('beforeinstallprompt', keep);
			};
		}
	};
}
