// The service worker's logic as plain functions: each takes the Cache and the network fetch as arguments,
// so the unit tests run it without a worker (S2-29a; F-050, F-051, F-056).

export type Progress = { done: number; total: number; failed: readonly string[]; stopped: boolean };

// A /models/ name carries its content hash, so changed bytes are a new name; pruneMedia drops the old copy at the next activate.
const isRest = (file: string) => file.startsWith('/media/') || file.startsWith('/models/');
// The host reads these itself and never serves them to the worker, so cache.addAll would fail on them.
const HOST_FILES = ['/_headers', '/_redirects'];

/** The files the site needs to open (first) and the media and models saved after it (rest). */
// shortcut: rest keeps list order, not first-lesson files first; redo when videos exist.
export function splitFiles(files: readonly string[]): { first: string[]; rest: string[] } {
	const kept = files.filter((file) => !HOST_FILES.includes(file));
	return { first: kept.filter((file) => !isRest(file)), rest: kept.filter(isRest) };
}

/**
 * Saves each file not yet in the cache, one at a time, and reports after each one. A file that fails is
 * listed and the loop goes on; a fetch that throws means the network is gone, so the loop stops. A redirect or
 * an HTML page (the host's answer for a missing file) is never saved under a media file's name.
 */
export async function installAll(
	cache: Cache,
	files: readonly string[],
	fetchFile: typeof fetch,
	onProgress: (p: Progress) => void
): Promise<void> {
	let done = 0;
	const failed: string[] = [];
	const report = (stopped: boolean) => onProgress({ done, total: files.length, failed: [...failed], stopped });
	for (const file of files) {
		if (!(await cache.match(file))) {
			let response: Response;
			try {
				response = await fetchFile(file);
			} catch {
				report(true);
				return;
			}
			const html = response.headers.get('Content-Type')?.startsWith('text/html') ?? false;
			const whole = response.status === 200 && !response.redirected && response.type !== 'opaque' && !html;
			// A full device refuses the put: that file counts as failed, so the page can tell and offer a retry.
			const kept = whole && (await cache.put(file, response).then(() => true, () => false));
			if (!kept) {
				failed.push(file);
				report(false);
				continue;
			}
		}
		done++;
		report(false);
	}
}

/** Only a whole (200), readable response from our own address is saved: never a 206, an opaque or another host's. */
export function cacheable(response: Response, origin: string): boolean {
	return response.status === 200 && response.type !== 'opaque' && response.url.startsWith(origin + '/');
}

/** The part of a saved file that a Range header asks for: 206, or 416 when it starts past the end. */
export async function rangeResponse(full: Response, header: string): Promise<Response> {
	const match = /^bytes=(\d*)-(\d*)$/.exec(header.trim());
	// A header we cannot read, or a reversed range, is ignored: the whole file (RFC 9110 § 14.2).
	if (!match || (match[1] === '' && match[2] === '') || (match[1] !== '' && match[2] !== '' && Number(match[1]) > Number(match[2]))) return full;
	const body = await full.blob();
	const size = body.size;
	let start: number;
	let end: number;
	if (match[1] === '') {
		start = Math.max(0, size - Number(match[2]));
		end = Number(match[2]) === 0 ? -1 : size - 1;
	} else {
		start = Number(match[1]);
		end = match[2] === '' ? size - 1 : Math.min(Number(match[2]), size - 1);
	}
	if (start >= size || start > end) {
		return new Response(null, { status: 416, headers: { 'Content-Range': `bytes */${size}` } });
	}
	const headers = new Headers({ 'Content-Range': `bytes ${start}-${end}/${size}`, 'Content-Length': String(end - start + 1) });
	const type = full.headers.get('Content-Type');
	if (type) headers.set('Content-Type', type);
	return new Response(body.slice(start, end + 1), { status: 206, headers });
}

/** The shell changes with each build; media keeps its name, so a deploy never downloads the videos again. */
export function cacheNames(version: string): { shell: string; media: string } {
	return { shell: `shell-${version}`, media: 'media-v1' };
}

/** Removes the saved media that this build no longer lists. */
export async function pruneMedia(cache: Cache, keep: readonly string[]): Promise<void> {
	for (const request of await cache.keys()) {
		if (!keep.includes(new URL(request.url).pathname)) await cache.delete(request);
	}
}

/** A message counts only when it comes from one of the worker's own pages (a Client has an id). */
// An object, not { id?: string }: TypeScript refuses a MessagePort source against a shape whose fields are all optional.
export function fromOwnClient(event: { source: object | null }): boolean {
	return event.source !== null && 'id' in event.source && typeof event.source.id === 'string';
}
