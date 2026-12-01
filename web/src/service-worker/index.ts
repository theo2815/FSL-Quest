// Keeps the built site on the device so it opens offline (NFR-35). Lesson downloads come in S2.
// Shape from https://svelte.dev/docs/kit/service-workers (SvelteKit 3).
import { self } from '$app/service-worker';
import { version } from '$app/env';
import { assets, immutable, prerendered } from '$app/manifest';

const CACHE = `cache-${version}`;

// The built files, the files in static/, and the prerendered pages. Their paths are relative to
// the base path, which is the worker's scope, so this turns them into absolute pathnames.
const FILES = [...immutable, ...assets, ...prerendered].map(
	(file) => new URL(file.path, self.registration.scope).pathname
);

self.addEventListener('install', (event) => {
	event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(FILES)));
});

self.addEventListener('activate', (event) => {
	event.waitUntil(
		caches
			.keys()
			.then((keys) => Promise.all(keys.filter((key) => key !== CACHE).map((key) => caches.delete(key))))
	);
});

self.addEventListener('fetch', (event) => {
	if (event.request.method !== 'GET') return;

	async function respond() {
		const url = new URL(event.request.url);
		const cache = await caches.open(CACHE);

		// Our own built files always come from the cache.
		if (FILES.includes(url.pathname)) {
			const cached = await cache.match(url.pathname);
			if (cached) return cached;
		}

		// Anything else: the network first, the cache when offline.
		try {
			const response = await fetch(event.request);
			if (response.status === 200 && url.origin === self.location.origin) {
				void cache.put(event.request, response.clone());
			}
			return response;
		} catch (error) {
			const cached = await cache.match(event.request);
			if (cached) return cached;
			throw error;
		}
	}

	event.respondWith(respond());
});
