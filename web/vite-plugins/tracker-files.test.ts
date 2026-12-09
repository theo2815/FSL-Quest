import type { IncomingMessage, ServerResponse } from 'node:http';
import { existsSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { Connect } from 'vite';
import { describe, expect, it } from 'vitest';
import { createSharedMiddleware } from './shared-files.ts';
import { wasmAssets, wasmDir, wasmFiles, wasmServerEntries } from './tracker-files.ts';

const pkg = fileURLToPath(new URL('../node_modules/@mediapipe/tasks-vision/', import.meta.url));
const { version } = JSON.parse(readFileSync(join(pkg, 'package.json'), 'utf8')) as { version: string };
const shared = fileURLToPath(new URL('../../shared', import.meta.url));

function get(mw: Connect.NextHandleFunction, url: string) {
	const out = { statusCode: 0, headers: {} as Record<string, unknown>, body: undefined as Buffer | undefined, next: false };
	const res = {
		set statusCode(code: number) {
			out.statusCode = code;
		},
		setHeader(name: string, value: unknown) {
			out.headers[name.toLowerCase()] = value;
		},
		end(chunk?: Buffer) {
			out.body = chunk;
		}
	} as unknown as ServerResponse;
	mw({ url, method: 'GET' } as IncomingMessage, res, () => (out.next = true));
	return out;
}

describe('tracker-files', () => {
	it('tracker-files: the wasm folder address is /models/wasm/ followed by the package version', () => {
		expect(version).toMatch(/^\d+\.\d+\.\d+$/);
		expect(wasmDir()).toBe(`/models/wasm/${version}`);
		// A version that is not plain digits never becomes part of an address or a file path.
		const odd = mkdtempSync(join(tmpdir(), 'fslq-tracker-'));
		writeFileSync(join(odd, 'package.json'), JSON.stringify({ version: '../../1.3.0' }));
		expect(() => wasmDir(odd)).toThrow(/tracker-files: .* version/);
	});

	it('tracker-files: every wasm file the plugin lists is in the package folder', () => {
		const files = wasmFiles();
		expect(files.length).toBeGreaterThan(0);
		for (const f of files) expect(existsSync(join(pkg, 'wasm', f.split('/').at(-1)!))).toBe(true);
	});

	it('tracker-files: wasmAssets gives each file as models/wasm/<version>/<name> with the package\'s bytes', () => {
		const assets = wasmAssets();
		expect(assets.map((a) => a.fileName)).toEqual(wasmFiles());
		for (const a of assets) {
			expect(a.fileName).toMatch(new RegExp(`^models/wasm/${version.replaceAll('.', '\\.')}/[\\w.]+$`));
			expect(a.source.equals(readFileSync(join(pkg, 'wasm', a.fileName.split('/').at(-1)!)))).toBe(true);
		}
	});

	it('tracker-files: a missing package folder stops the build with a message that says npm ci', () => {
		const missing = join(mkdtempSync(join(tmpdir(), 'fslq-tracker-')), 'tasks-vision');
		for (const call of [() => wasmDir(missing), () => wasmFiles(missing), () => wasmAssets(missing), () => wasmServerEntries(missing)])
			expect(call).toThrow(/tracker-files: .* is missing; run npm ci/);
	});

	it('tracker-files: dev middleware serves exact allowlisted wasm paths and refuses path traversal', () => {
		const mw = createSharedMiddleware(shared, wasmServerEntries());
		for (const f of wasmFiles()) {
			const hit = get(mw, `/${f}`);
			expect(hit.statusCode).toBe(200);
			expect(hit.headers['content-type']).toBe(f.endsWith('.wasm') ? 'application/wasm' : 'text/javascript');
			expect(hit.body!.equals(readFileSync(join(pkg, 'wasm', f.split('/').at(-1)!)))).toBe(true);
		}
		const dir = wasmDir();
		for (const url of [
			`${dir}/../../package.json`,
			`${dir}/%2e%2e/%2e%2e/package.json`,
			`${dir}/..%5c..%5cpackage.json`,
			`${dir}\\..\\..\\package.json`,
			`${dir}/vision_wasm_internal.wasm.map`,
			`${dir}/`,
			`/models/wasm/0.0.0/vision_wasm_module_internal.wasm`
		]) {
			const miss = get(mw, url);
			expect(miss.statusCode, url).toBe(404);
			expect(miss.next, url).toBe(false);
		}
	});
});
