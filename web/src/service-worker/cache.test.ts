import { describe, expect, test } from 'vitest';
import {
	cacheable,
	cacheNames,
	fromOwnClient,
	installAll,
	pruneMedia,
	rangeResponse,
	splitFiles
} from './cache.ts';

const ORIGIN = 'https://app.test';

// A Cache that keeps Responses in a Map, keyed by pathname.
class FakeCache {
	map = new Map<string, Response>();
	private key(req: RequestInfo | URL) {
		return typeof req === 'string' ? req : new URL(req instanceof Request ? req.url : req).pathname;
	}
	match(req: RequestInfo | URL) {
		return Promise.resolve(this.map.get(this.key(req))?.clone());
	}
	put(req: RequestInfo | URL, res: Response) {
		this.map.set(this.key(req), res);
		return Promise.resolve();
	}
	delete(req: RequestInfo | URL) {
		return Promise.resolve(this.map.delete(this.key(req)));
	}
	keys() {
		return Promise.resolve([...this.map.keys()].map((path) => new Request(ORIGIN + path)));
	}
}
const fake = () => new FakeCache();
const asCache = (cache: FakeCache) => cache as unknown as Cache;
// The network as installAll calls it: with a path. A throw from the answer is a network error.
const network = (answer: (path: string) => Response): typeof fetch => (input) =>
	new Promise((resolve) => resolve(answer(input as string)));

// A response as fetch would give it: with a url and a type.
function response(body: string, init: ResponseInit = {}, url = ORIGIN + '/a.js', type: ResponseType = 'basic') {
	const res = new Response(body, init);
	Object.defineProperty(res, 'url', { value: url });
	Object.defineProperty(res, 'type', { value: type });
	return res;
}

type Progress = { done: number; total: number; failed: readonly string[]; stopped: boolean };

describe('splitFiles', () => {
	test('splitFiles puts built files in first and media and models in rest', () => {
		const files = ['/', '/_app/a.js', '/media/a.mp4', '/models/m.bin', '/200.html', '/media/b.mp4'];
		expect(splitFiles(files)).toEqual({
			first: ['/', '/_app/a.js', '/200.html'],
			rest: ['/media/a.mp4', '/models/m.bin', '/media/b.mp4']
		});
	});

	test('splitFiles keeps hashed models files and the wasm folder in rest, never in first', () => {
		const files = ['/', '/models/checker.aaaaaaaaaaaa.json', '/models/wasm/1.2.3/vision_wasm_internal.wasm', '/media/a.mp4'];
		expect(splitFiles(files)).toEqual({
			first: ['/'],
			rest: ['/models/checker.aaaaaaaaaaaa.json', '/models/wasm/1.2.3/vision_wasm_internal.wasm', '/media/a.mp4']
		});
	});

	test('splitFiles leaves out _headers and _redirects', () => {
		const { first, rest } = splitFiles(['/_headers', '/_redirects', '/index.html']);
		expect([...first, ...rest]).toEqual(['/index.html']);
	});
});

describe('installAll', () => {
	test('installAll saves every file and reports done and total after each one', async () => {
		const cache = fake();
		const seen: Progress[] = [];
		const files = ['/media/a.mp4', '/media/b.mp4'];
		await installAll(asCache(cache), files, network((f) => response(`body of ${f}`, {}, ORIGIN + f)), (p) => seen.push(p));
		expect([...cache.map.keys()]).toEqual(files);
		expect(seen.map((p) => [p.done, p.total])).toEqual([
			[1, 2],
			[2, 2]
		]);
	});

	test('installAll saves a new hashed name and a second run fetches nothing again', async () => {
		const cache = fake();
		await cache.put('/models/checker.aaaaaaaaaaaa.json', new Response('old'));
		const fetched: string[] = [];
		const net = network((f) => {
			fetched.push(f);
			return response(`body of ${f}`, {}, ORIGIN + f);
		});
		const files = ['/models/checker.bbbbbbbbbbbb.json', '/models/wasm/1.2.3/vision_wasm_internal.wasm', '/media/a.mp4'];
		await installAll(asCache(cache), files, net, () => {});
		expect(fetched).toEqual(files);
		expect(await (await cache.match('/models/checker.bbbbbbbbbbbb.json'))!.text()).toBe('body of /models/checker.bbbbbbbbbbbb.json');
		fetched.length = 0;
		await installAll(asCache(cache), files, net, () => {});
		expect(fetched).toEqual([]);
	});

	test('installAll goes on after one file fails and lists it as failed', async () => {
		const cache = fake();
		const seen: Progress[] = [];
		const files = ['/media/a.mp4', '/media/gone.mp4', '/media/moved.mp4', '/media/page.mp4', '/media/c.mp4'];
		const fetchFile = network((f) => {
			if (f === '/media/gone.mp4') return response('', { status: 404 }, ORIGIN + f);
			if (f === '/media/page.mp4') return response('<html>', { headers: { 'Content-Type': 'text/html' } }, ORIGIN + f);
			const res = response('x', {}, ORIGIN + f);
			if (f === '/media/moved.mp4') Object.defineProperty(res, 'redirected', { value: true });
			return res;
		});
		await installAll(asCache(cache), files, fetchFile, (p) => seen.push(p));
		expect([...cache.map.keys()]).toEqual(['/media/a.mp4', '/media/c.mp4']);
		expect(seen.at(-1)).toEqual({ done: 2, total: 5, failed: ['/media/gone.mp4', '/media/moved.mp4', '/media/page.mp4'], stopped: false });
	});

	test('installAll is stopped when the network is gone and reports stopped', async () => {
		const cache = fake();
		const seen: Progress[] = [];
		let calls = 0;
		const fetchFile = network((f) => {
			calls++;
			if (f !== '/media/a.mp4') throw new TypeError('Failed to fetch');
			return response('x', {}, ORIGIN + f);
		});
		await installAll(asCache(cache), ['/media/a.mp4', '/media/b.mp4', '/media/c.mp4'], fetchFile, (p) => seen.push(p));
		expect(calls).toBe(2);
		expect(seen.at(-1)).toEqual({ done: 1, total: 3, failed: [], stopped: true });
	});
});

describe('cacheable', () => {
	test('cacheable accepts a same-origin 200 and refuses a 206', () => {
		expect(cacheable(response('x'), ORIGIN)).toBe(true);
		expect(cacheable(response('x', { status: 206 }), ORIGIN)).toBe(false);
	});

	test('cacheable refuses a cross-origin response', () => {
		expect(cacheable(response('x', {}, 'https://other.test/a.js', 'cors'), ORIGIN)).toBe(false);
		expect(cacheable(response('x', {}, ORIGIN + '.other.test/a.js', 'cors'), ORIGIN)).toBe(false);
	});

	test('cacheable refuses an opaque response', () => {
		expect(cacheable(response('', { status: 200 }, ORIGIN + '/a.js', 'opaque'), ORIGIN)).toBe(false);
	});
});

describe('rangeResponse', () => {
	const BYTES = Array.from({ length: 200 }, (_, i) => String.fromCharCode(65 + (i % 26))).join('');
	const full = () => new Response(BYTES, { headers: { 'Content-Type': 'video/mp4' } });

	test('rangeResponse bytes=0-99 gives 206 with Content-Range bytes 0-99/N', async () => {
		const res = await rangeResponse(full(), 'bytes=0-99');
		expect(res.status).toBe(206);
		expect(res.headers.get('Content-Range')).toBe('bytes 0-99/200');
		expect(await res.text()).toBe(BYTES.slice(0, 100));
	});

	test('rangeResponse bytes=100- reads to the end', async () => {
		const res = await rangeResponse(full(), 'bytes=100-');
		expect(res.headers.get('Content-Range')).toBe('bytes 100-199/200');
		expect(await res.text()).toBe(BYTES.slice(100));
	});

	test('rangeResponse bytes=-50 reads the last 50 bytes', async () => {
		const res = await rangeResponse(full(), 'bytes=-50');
		expect(res.headers.get('Content-Range')).toBe('bytes 150-199/200');
		expect(await res.text()).toBe(BYTES.slice(150));
	});

	test('rangeResponse keeps the content type', async () => {
		const res = await rangeResponse(full(), 'bytes=0-9');
		expect(res.headers.get('Content-Type')).toBe('video/mp4');
		expect(res.headers.get('Content-Length')).toBe('10');
	});

	test('rangeResponse of a start past the end gives 416', async () => {
		const res = await rangeResponse(full(), 'bytes=500-');
		expect(res.status).toBe(416);
		expect(res.headers.get('Content-Range')).toBe('bytes */200');
		expect((await rangeResponse(full(), 'bytes=50-10')).status).toBe(200);
	});
});

describe('the worker', () => {
	test('fromOwnClient ignores a message that has no client as source', () => {
		expect(fromOwnClient({ source: null })).toBe(false);
		expect(fromOwnClient({ source: {} })).toBe(false);
		expect(fromOwnClient({ source: { id: 'client-1' } })).toBe(true);
	});

	test('cacheNames: the media cache name does not change with the build version', () => {
		const one = cacheNames('1');
		const two = cacheNames('2');
		expect(one.media).toBe(two.media);
		expect(one.shell).not.toBe(two.shell);
		expect(one.shell.startsWith('shell-')).toBe(true);
	});

	test('pruneMedia drops the copy under the old hashed name when the build lists the new one', async () => {
		const cache = fake();
		const keep = ['/models/checker.bbbbbbbbbbbb.json', '/models/wasm/1.2.3/vision_wasm_internal.wasm', '/media/a.mp4'];
		for (const path of ['/models/checker.aaaaaaaaaaaa.json', ...keep]) await cache.put(path, new Response('x'));
		await pruneMedia(asCache(cache), keep);
		expect([...cache.map.keys()]).toEqual(keep);
	});

	test('pruneMedia keeps listed files and removes the others', async () => {
		const cache = fake();
		for (const path of ['/media/a.mp4', '/media/old.mp4', '/models/m.bin']) await cache.put(path, new Response('x'));
		await pruneMedia(asCache(cache), ['/media/a.mp4', '/models/m.bin']);
		expect([...cache.map.keys()]).toEqual(['/media/a.mp4', '/models/m.bin']);
	});
});
