// The kind of build (S2-16, FR-21, F-014), remote constants (S4-03, F-318, F-379, G-12), and camera build switches
// (S3-09c, F-213, F-270, F-432, F-439): FSLQ_BUILD is dev (the default), study or normal, compiled in as __FSLQ_BUILD__
// alongside __FSLQ_SUPABASE_URL__, __FSLQ_SUPABASE_KEY__, __FSLQ_BUILD_NO__, __FSLQ_TESTLOGIN__ and __FSLQ_CHECKER__.
// FSLQ_CHECKER is real (default) or standin, and FSLQ_CAMERA_LIST replaces shared/content/camera-list.json for dev and
// study builds; both stop a normal build unconditionally. With FSLQ_CAMERA_LIST unset, a dev or study build and dev
// server read the website's own list web/camera-list.json instead (S3-31aw, F-431): the letters with a checker entry,
// which tools/content.py checks. A normal build keeps the shared list, and so do the gallery build and Vitest (mode
// test). A normal build first runs the content check, so it fails while any sign is draft, lacks its SR-17 record or has
// a camera-list entry that has not passed. The gallery build is always dev with test-only login and camera overrides
// off and checks nothing.
import { spawnSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import type { Plugin } from 'vite';
import type { BuildKind } from '../src/lib/core/content.ts';
import { buildKind } from '../src/lib/data/buildKind.ts';

const LOCAL_SUPABASE_URL = 'http://127.0.0.1:54321';

export type RemoteConstants = { url: string; key: string; buildNo: number; testLogin: boolean };

/** Pure validation of build-time remote constants. Stops the build with a `build-kind:` error on any bad combination. */
export function remoteConstants(kind: BuildKind, env: Record<string, string | undefined>): RemoteConstants {
	const rawBuild = env.FSLQ_BUILD_NO;
	let buildNo = 1;
	if (rawBuild !== undefined && rawBuild !== '') {
		if (!/^[1-9]\d*$/.test(rawBuild) || !Number.isSafeInteger(Number(rawBuild))) {
			throw new Error(`build-kind: FSLQ_BUILD_NO must be a whole number of at least 1 (got "${rawBuild}"); unset it to use 1`);
		}
		buildNo = Number(rawBuild);
	}

	const rawLogin = env.FSLQ_TESTLOGIN;
	if (rawLogin !== undefined && rawLogin !== '' && rawLogin !== '1') {
		throw new Error(`build-kind: FSLQ_TESTLOGIN must be 1 or unset (got "${rawLogin}"); unset it for normal builds`);
	}
	const testLogin = rawLogin === '1';

	if (kind !== 'dev') {
		if (testLogin) {
			throw new Error(`build-kind: FSLQ_TESTLOGIN is allowed only in a dev build (got ${kind}); unset FSLQ_TESTLOGIN`);
		}
		return { url: '', key: '', buildNo, testLogin: false };
	}

	const url = (env.FSLQ_SUPABASE_URL ?? '').trim() || LOCAL_SUPABASE_URL;
	let parsed: URL;
	try {
		parsed = new URL(url);
	} catch {
		throw new Error(`build-kind: FSLQ_SUPABASE_URL is not a valid URL ("${url}"); use 127.0.0.1 or localhost`);
	}
	if (
		(parsed.protocol !== 'http:' && parsed.protocol !== 'https:') ||
		(parsed.hostname !== '127.0.0.1' && parsed.hostname !== 'localhost') ||
		parsed.username ||
		parsed.password
	) {
		throw new Error(`build-kind: a dev build only accepts a 127.0.0.1 or localhost Supabase address (got "${url}"); unset FSLQ_SUPABASE_URL for ${LOCAL_SUPABASE_URL}`);
	}

	const key = (env.FSLQ_SUPABASE_KEY ?? '').trim();
	if (testLogin && !key) {
		throw new Error('build-kind: FSLQ_TESTLOGIN=1 requires FSLQ_SUPABASE_KEY from the local stack');
	}
	return { url, key, buildNo, testLogin };
}

export type CameraPluginConfig = { checker: 'real' | 'standin'; cameraList: string | undefined };

/** Pure validation of build-time camera stand-in and camera-list override settings (S3-09c). */
export function cameraPluginConfig(kind: BuildKind, env: Record<string, string | undefined>): CameraPluginConfig {
	const checker = env.FSLQ_CHECKER ?? 'real';
	if (checker !== 'real' && checker !== 'standin') {
		throw new Error(`build-kind: unknown FSLQ_CHECKER "${checker}": use real or standin`);
	}
	if (checker === 'standin' && kind === 'normal') {
		throw new Error('build-kind: the stand-in checker cannot be built into a normal build');
	}
	const cameraList = (env.FSLQ_CAMERA_LIST ?? '').trim() || undefined;
	if (cameraList && kind === 'normal') {
		throw new Error('build-kind: FSLQ_CAMERA_LIST cannot be set in a normal build');
	}
	return { checker, cameraList };
}

export function buildKindPlugin(): Plugin {
	let kind = buildKind('dev');
	let cameraList: string | undefined;
	return {
		name: 'build-kind',
		enforce: 'pre',
		config(_, { mode }) {
			kind = mode === 'gallery' ? 'dev' : buildKind(process.env.FSLQ_BUILD ?? 'dev');
			const env =
				mode === 'gallery'
					? { ...process.env, FSLQ_TESTLOGIN: undefined, FSLQ_CHECKER: undefined, FSLQ_CAMERA_LIST: undefined }
					: process.env;
			const remote = remoteConstants(kind, env);
			const camera = cameraPluginConfig(kind, env);
			// Paths from web/, where every npm script runs.
			cameraList = camera.cameraList ?? (mode === 'gallery' || mode === 'test' ? undefined : 'camera-list.json');
			return {
				define: {
					__FSLQ_BUILD__: JSON.stringify(kind),
					__FSLQ_SUPABASE_URL__: JSON.stringify(remote.url),
					__FSLQ_SUPABASE_KEY__: JSON.stringify(remote.key),
					__FSLQ_BUILD_NO__: JSON.stringify(remote.buildNo),
					__FSLQ_TESTLOGIN__: JSON.stringify(remote.testLogin),
					__FSLQ_CHECKER__: JSON.stringify(camera.checker)
				}
			};
		},
		load(id) {
			if (kind === 'normal' || !cameraList) return;
			const clean = id.split(/[?#]/, 1)[0].replaceAll('\\', '/');
			if (clean.endsWith('/shared/content/camera-list.json')) {
				return readFileSync(resolve(process.cwd(), cameraList), 'utf-8');
			}
		},
		buildStart() {
			if (kind !== 'normal') return;
			// Paths from web/, where every npm script runs. The folder the site bundles is always checked; FSLQ_CONTENT_DIR
			// adds another (verify.py's planted copy), never replaces it.
			const dirs = new Set([process.env.FSLQ_CONTENT_DIR ?? '../shared/content', '../shared/content']);
			for (const dir of dirs) {
				const p = spawnSync('python', ['-X', 'utf8', '../tools/content.py', dir, '--build', 'normal'], { encoding: 'utf-8' });
				if (p.error) throw new Error(`build-kind: the content check did not start: ${p.error.message}`);
				if (p.status === 0) continue;
				// The FAIL lines name sign IDs; with none, the check itself broke and its last error line says why.
				const fails = (p.stdout ?? '').split('\n').filter((l) => l.startsWith('FAIL'));
				const why = fails.length ? fails : (p.stderr ?? '').trim().split('\n').slice(-1);
				throw new Error(`build-kind: a normal build needs reviewed content\n${why.join('\n')}`);
			}
		}
	};
}
