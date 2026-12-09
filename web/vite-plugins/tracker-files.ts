// Carries the hand tracker's wasm files from the installed package into the built site as models/wasm/<version>/<name>
// (F-272, F-249): they are served from our own address, never kept in the repo, never put in shared/ (Android never sees them).
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { Plugin } from 'vite';
import type { ExtraAsset } from './shared-files.ts';

// The pair a modern Chrome's module worker fetched in the SC-2 trial (S3-01 Result 12); a browser that needs the
// classic pair gets the failure too-old from the worker (S3-15c).
const WASM_FILES = ['vision_wasm_module_internal.js', 'vision_wasm_module_internal.wasm'];
const PACKAGE = fileURLToPath(new URL('../node_modules/@mediapipe/tasks-vision/', import.meta.url));

function need(path: string): string {
	if (!existsSync(path)) throw new Error(`tracker-files: ${path} is missing; run npm ci`);
	return path;
}

/** The folder address a page gives the tracker (no trailing slash: the library adds '/<name>'). */
export function wasmDir(pkg = PACKAGE): string {
	const path = need(join(pkg, 'package.json'));
	const { version } = JSON.parse(readFileSync(path, 'utf8')) as { version: unknown };
	// The version becomes part of an address and a file path: only an exact x.y.z is let through.
	if (typeof version !== 'string' || !/^\d+\.\d+\.\d+$/.test(version)) throw new Error(`tracker-files: ${path} has an unexpected version`);
	return `/models/wasm/${version}`;
}

/** Each wasm file's saved name, no leading slash: the form of savedFiles. */
export function wasmFiles(pkg = PACKAGE): string[] {
	const dir = wasmDir(pkg).slice(1);
	return WASM_FILES.map((name) => `${dir}/${name}`);
}

/** Each wasm file with the package's bytes, for the build. */
export function wasmAssets(pkg = PACKAGE): { fileName: string; source: Buffer }[] {
	return wasmFiles(pkg).map((fileName, i) => ({ fileName, source: readFileSync(need(join(pkg, 'wasm', WASM_FILES[i]))) }));
}

/** Each wasm file's address and source file, for the dev server's exact allowlist (F-412, F-438). */
export function wasmServerEntries(pkg = PACKAGE): ExtraAsset[] {
	return wasmFiles(pkg).map((f, i) => ({
		url: `/${f}`,
		from: need(join(pkg, 'wasm', WASM_FILES[i])),
		contentType: f.endsWith('.wasm') ? 'application/wasm' : 'text/javascript'
	}));
}

// Dev serving goes through sharedFiles({ extraAssets: wasmServerEntries() }): its exact-Map middleware answers every
// /models/* address first, so a second middleware here would never be reached.
export function trackerFiles(): Plugin {
	return {
		name: 'fsl-tracker-files',
		generateBundle() {
			if (this.environment.name !== 'client') return;
			for (const { fileName, source } of wasmAssets()) this.emitFile({ type: 'asset', fileName, source });
		}
	};
}
