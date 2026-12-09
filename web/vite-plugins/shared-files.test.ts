import type { IncomingMessage, ServerResponse } from 'node:http';
import { mkdirSync, mkdtempSync, symlinkSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { Connect, ViteDevServer } from 'vite';
import { describe, expect, it } from 'vitest';
import { createSharedMiddleware, listShared, savedFiles, sharedFiles } from './shared-files.ts';

// Minimal mock HTTP call against the Connect middleware so traversal and header checks run directly.
function callMiddleware(mw: Connect.NextHandleFunction, url: string, method = 'GET') {
	let statusCode = 0;
	const headers: Record<string, string | number | string[]> = {};
	let body: Buffer | string | undefined;
	let ended = false;
	let nextCalled = false;
	const req = { url, method } as IncomingMessage;
	const res = {
		get statusCode() {
			return statusCode;
		},
		set statusCode(code: number) {
			statusCode = code;
		},
		setHeader(name: string, value: string | number | string[]) {
			headers[name.toLowerCase()] = value;
			return this;
		},
		end(chunk?: Buffer | string) {
			ended = true;
			body = chunk;
			return this;
		}
	} as unknown as ServerResponse;
	mw(req, res, () => {
		nextCalled = true;
	});
	return { statusCode, headers, body, ended, nextCalled };
}

// A throw-away shared/ folder holding the given files.
function shared(...files: string[]): string {
	const root = mkdtempSync(join(tmpdir(), 'shared-files-'));
	for (const f of files) {
		mkdirSync(dirname(join(root, f)), { recursive: true });
		writeFileSync(join(root, f), 'x');
	}
	return root;
}

const targets = (root: string) => listShared(root).map((f) => f.to).sort();

describe('shared-files', () => {
	it('shared-files: lists a file under shared/media and shared/models', () => {
		const root = shared('media/sign-a/video.mp4', 'models/hands.task');
		expect(listShared(root)).toEqual(
			expect.arrayContaining([
				{ from: join(root, 'media/sign-a/video.mp4'), to: 'media/sign-a/video.mp4' },
				{ from: join(root, 'models/hands.task'), to: 'models/hands.task' }
			])
		);
		expect(targets(root)).toEqual(['media/sign-a/video.mp4', 'models/hands.task']);
	});

	it('shared-files: a recording file (.hc or under recordings/) stops the build', () => {
		expect(() => listShared(shared('media/x.hc'))).toThrow(/media\/x\.hc/);
		expect(() => listShared(shared('models/recordings/take.mp4'))).toThrow(/recordings/);
		expect(() => listShared(shared('media/X.HC'))).toThrow(/X\.HC/);
		expect(() => listShared(shared('media/Recordings/take.mp4'))).toThrow(/Recordings/);
	});

	it('shared-files: .gitkeep, README files and list.json are not carried', () => {
		const root = shared('media/.gitkeep', 'models/.gitkeep', 'media/README.md', 'models/README', 'media/list.json', 'media/a.mp4');
		expect(targets(root)).toEqual(['media/a.mp4']);
	});

	it('shared-files: a file outside shared/media and shared/models is not carried', () => {
		const root = shared('content/signs/sign-a.json', 'text/common.json', 'rules/numbers.json', 'mediax/a.mp4');
		expect(targets(root)).toEqual([]);
		// A link inside media could pull in any outside file, so it stops the build ('junction' needs no admin on Windows).
		const outside = shared('take.mp4');
		const linked = shared('media/a.mp4');
		symlinkSync(outside, join(linked, 'media/link'), 'junction');
		expect(() => listShared(linked)).toThrow(/link/);
	});

	it('shared-files: dev middleware serves allowlisted /media and /models files with MIME types', () => {
		const root = shared(
			'media/alphabet/a.webp',
			'media/photo.jpg',
			'models/checker.json',
			'models/hand.wasm',
			'models/worker.js',
			'models/hands.task'
		);
		const mw = createSharedMiddleware(root);
		const cases: [string, string][] = [
			['/media/alphabet/a.webp', 'image/webp'],
			['/media/alphabet/a.webp?v=1', 'image/webp'],
			['/media/photo.jpg', 'image/jpeg'],
			['/models/checker.json', 'application/json'],
			['/models/hand.wasm', 'application/wasm'],
			['/models/worker.js', 'text/javascript'],
			['/models/hands.task', 'application/octet-stream']
		];
		for (const [url, mime] of cases) {
			const res = callMiddleware(mw, url);
			expect(res.statusCode).toBe(200);
			expect(res.headers['content-type']).toBe(mime);
			expect(res.headers['x-content-type-options']).toBe('nosniff');
			expect(res.body).toEqual(Buffer.from('x'));
			expect(res.nextCalled).toBe(false);
		}
		const head = callMiddleware(mw, '/media/alphabet/a.webp', 'HEAD');
		expect(head.statusCode).toBe(200);
		expect(head.headers['content-type']).toBe('image/webp');
		expect(head.body).toBeUndefined();
		expect(head.nextCalled).toBe(false);

		const passthrough = callMiddleware(mw, '/lesson/lesson-alphabet-1');
		expect(passthrough.nextCalled).toBe(true);
		expect(passthrough.ended).toBe(false);
	});

	it('shared-files: dev middleware refuses traversal, hidden files, non-GET/HEAD, and bad encoding', () => {
		const root = shared('media/alphabet/a.webp', 'media/list.json', 'media/.gitkeep', 'media/README.md', 'models/README');
		writeFileSync(join(root, '.dev.vars'), 'SECRET=1');
		const mw = createSharedMiddleware(root);
		const blocked = [
			'/media/../../.dev.vars',
			'/media/%2e%2e/list.json',
			'/media/..\\package.json',
			'/media/list.json',
			'/media/.gitkeep',
			'/media/README.md',
			'/models/README',
			'/media/alphabet/../alphabet/a.webp',
			'/media/missing.webp',
			'/MEDIA/../../.dev.vars'
		];
		for (const url of blocked) {
			const res = callMiddleware(mw, url);
			expect(res.statusCode, url).toBe(404);
			expect(res.nextCalled, url).toBe(false);
			expect(res.body, url).toBeUndefined();
		}
		const post = callMiddleware(mw, '/media/alphabet/a.webp', 'POST');
		expect(post.statusCode).toBe(405);
		expect(post.nextCalled).toBe(false);
		const badUri = callMiddleware(mw, '/media/%E0%A4%A');
		expect(badUri.statusCode).toBe(400);
		expect(badUri.nextCalled).toBe(false);
	});

	it('shared-files: plugin wires configureServer and rejects .hc and symlink fixtures', async () => {
		const root = shared('media/alphabet/a.webp');
		const plugin = sharedFiles({ root });
		expect(plugin.apply).toBeUndefined();
		const used: Connect.NextHandleFunction[] = [];
		const hook = plugin.configureServer;
		const fn = typeof hook === 'function' ? hook : hook?.handler;
		expect(fn).toBeTypeOf('function');
		await fn!.call({} as never, { middlewares: { use: (mw: Connect.NextHandleFunction) => used.push(mw) } } as unknown as ViteDevServer);
		expect(used).toHaveLength(1);
		expect(callMiddleware(used[0], '/media/alphabet/a.webp').statusCode).toBe(200);
		expect(callMiddleware(used[0], '/media/../../.dev.vars').statusCode).toBe(404);

		expect(() => createSharedMiddleware(shared('media/take.hc'))).toThrow(/take\.hc/);
		const outside = shared('secret.txt');
		const linked = shared('media/a.webp');
		symlinkSync(outside, join(linked, 'media/link'), 'junction');
		expect(() => createSharedMiddleware(linked)).toThrow(/link/);
	});

	it('shared-files: savedFiles and virtual:fslq-saved-files export all 52 alphabet media paths and skip metadata', () => {
		const realShared = fileURLToPath(new URL('../../shared', import.meta.url));
		const letters = Array.from({ length: 26 }, (_, i) => String.fromCharCode(97 + i));
		const expected52 = letters.flatMap((l) => [`media/alphabet/${l}.webp`, `media/alphabet/${l}-quiz.webp`]).sort();

		const listed = savedFiles(realShared);
		expect(listed).toEqual(expect.arrayContaining(expected52));
		expect(listed.every((p) => p.startsWith('media/') && !p.startsWith('/'))).toBe(true);
		expect(listed.some((p) => p.endsWith('list.json') || p.endsWith('.gitkeep') || /README/i.test(p) || p.endsWith('.hc'))).toBe(false);

		const temp = shared('media/alphabet/a.webp', 'media/list.json', 'media/.gitkeep', 'media/README.md', 'models/checker.json');
		expect(savedFiles(temp)).toEqual(['media/alphabet/a.webp']);
		expect(savedFiles(temp, ['models/checker.json'])).toEqual(['media/alphabet/a.webp', 'models/checker.json']);
		expect(() => savedFiles(shared('media/take.hc'))).toThrow(/take\.hc/);

		const plugin = sharedFiles({ root: realShared });
		const resolveHook = plugin.resolveId;
		const resolveFn = typeof resolveHook === 'function' ? resolveHook : resolveHook?.handler;
		const loadHook = plugin.load;
		const loadFn = typeof loadHook === 'function' ? loadHook : loadHook?.handler;
		expect(resolveFn).toBeTypeOf('function');
		expect(loadFn).toBeTypeOf('function');

		const resolved = resolveFn!.call({} as never, 'virtual:fslq-saved-files', undefined, { attributes: {}, isEntry: false });
		expect(resolved).toBeTypeOf('string');
		expect(resolveFn!.call({} as never, 'virtual:other', undefined, { attributes: {}, isEntry: false })).toBeUndefined();

		const code = loadFn!.call({} as never, resolved as string);
		expect(code).toBeTypeOf('string');
		const match = /^export default (\[[\s\S]*\]);$/.exec(code as string);
		expect(match).not.toBeNull();
		const exported = JSON.parse(match![1]) as string[];
		expect(exported).toEqual(listed);
		expect(loadFn!.call({} as never, 'other-id')).toBeUndefined();
	});
});
