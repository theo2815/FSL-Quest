// Keeps the built site on the device so it opens offline (NFR-35), then saves the media and models one by one
// while the site already runs (NFR-04). The logic is in cache.ts (S2-29a).
// Shape from https://svelte.dev/docs/kit/service-workers (SvelteKit 3).
import { self } from '$app/service-worker';
import { version } from '$app/env';
import { assets, immutable, prerendered } from '$app/manifest';
import savedFiles from 'virtual:fslq-saved-files';
import { cacheable, cacheNames, fromOwnClient, installAll, pruneMedia, rangeResponse, splitFiles, type Progress } from './cache.ts';

const NAMES = cacheNames(version);

// The built files, the files in static/, and the prerendered pages. Their paths are relative to
// the base path, which is the worker's scope, so this turns them into absolute pathnames.
const { first, rest } = splitFiles([
	...[...immutable, ...assets, ...prerendered].map((file) => new URL(file.path, self.registration.scope).pathname),
	...savedFiles.map((file) => new URL(file, self.registration.scope).pathname)
]);
// The page that opens an address with an ID, which has no page of its own (S2-09).
const FALLBACK = new URL('200.html', self.registration.scope).pathname;

let progress: Omit<Progress, 'failed'> = { done: 0, total: rest.length, stopped: false };
let saving: Promise<void> | undefined;
let saved = false;

async function tellPages() {
	for (const client of await self.clients.matchAll()) client.postMessage({ type: 'offline-progress', ...progress });
}

/** Recounts already-cached entries in media-v1 so a wake-from-sleep never flashes 0/N or reruns installAll (F-414). */
async function recountMedia(cache: Cache): Promise<boolean> {
	if (rest.length === 0) {
		saved = true;
		return true;
	}
	const keys = new Set((await cache.keys()).map((req) => new URL(req.url).pathname));
	const done = rest.filter((file) => keys.has(file)).length;
	const allSaved = done === rest.length;
	progress = { done, total: rest.length, stopped: allSaved ? false : progress.stopped };
	if (allSaved) saved = true;
	return allSaved;
}

// One run at a time; a run that ends without the network going away is not started again until a retry.
function saveRest(): Promise<void> {
	saving ??= caches
		.open(NAMES.media)
		.then(async (cache) => {
			if (await recountMedia(cache)) return;
			await installAll(cache, rest, fetch, ({ done, total, stopped }) => {
				progress = { done, total, stopped };
				void tellPages();
			});
			saved = !progress.stopped;
		})
		.finally(() => {
			saving = undefined;
		});
	return saving;
}

// The site cannot work offline without the first files, so a failed install is right here.
self.addEventListener('install', (event) => {
	event.waitUntil(caches.open(NAMES.shell).then((cache) => cache.addAll([...first, FALLBACK])));
});

// A deploy deletes the old shell only; the media cache keeps every file this build still lists (F-056).
// The media download is not awaited here: fetches wait while the worker is activating.
self.addEventListener('activate', (event) => {
	event.waitUntil(
		(async () => {
			const keys = await caches.keys();
			await Promise.all(keys.filter((key) => key.startsWith('shell-') && key !== NAMES.shell).map((key) => caches.delete(key)));
			await pruneMedia(await caches.open(NAMES.media), rest);
			await self.clients.claim();
			void saveRest();
		})()
	);
});

self.addEventListener('message', (event) => {
	if (!fromOwnClient(event)) return;
	const type: unknown = (event.data as { type?: unknown } | null)?.type;
	if (type === 'offline-status') {
		event.waitUntil(
			(async () => {
				if (!saved) await recountMedia(await caches.open(NAMES.media));
				event.source?.postMessage({ type: 'offline-progress', ...progress });
				if (!saved) await saveRest();
			})()
		);
	}
	if (type === 'offline-retry') {
		saved = false;
		event.waitUntil(saveRest());
	}
});

self.addEventListener('fetch', (event) => {
	if (event.request.method !== 'GET') return;
	// Each page request keeps the worker alive while the media download runs, and restarts it after the worker slept.
	if (!saved) event.waitUntil(saveRest());

	async function respond() {
		const url = new URL(event.request.url);
		const cache = await caches.open(NAMES.shell);
		const copy = (await cache.match(url.pathname)) ?? (await (await caches.open(NAMES.media)).match(url.pathname));

		// Our own built files, media and models (a part of one from the saved copy, also offline, F-051) always come
		// from the cache; a models file carries its hash in its name, so a retrained file is a new address (F-255).
		const listed = first.includes(url.pathname) || rest.includes(url.pathname);
		const range = event.request.headers.get('Range');
		if (listed && copy) return range ? rangeResponse(copy, range) : copy;

		// Anything else: the network first, the cache when offline. An address with no page gets 200.html.
		const fallback = async () => (event.request.mode === 'navigate' ? cache.match(FALLBACK) : undefined);
		try {
			const response = await fetch(event.request);
			if (response.status === 404) return (await fallback()) ?? response;
			// Never a 206 or another host's response (F-051). Media goes only into its own cache, by installAll. The key is
			// the address alone, so no header of the request is stored.
			if (!rest.includes(url.pathname) && cacheable(response, self.location.origin)) void cache.put(event.request.url, response.clone());
			return response;
		} catch (error) {
			const cached = (await cache.match(event.request)) ?? (await fallback());
			if (cached) return cached;
			throw error;
		}
	}

	event.respondWith(respond());
});
