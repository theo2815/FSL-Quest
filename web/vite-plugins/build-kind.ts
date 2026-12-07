// The kind of build (S2-16, FR-21, F-014) and remote constants (S4-03, F-318, F-379, G-12): FSLQ_BUILD is dev (the
// default), study or normal, compiled in as __FSLQ_BUILD__ alongside __FSLQ_SUPABASE_URL__, __FSLQ_SUPABASE_KEY__,
// __FSLQ_BUILD_NO__ and __FSLQ_TESTLOGIN__. A normal build first runs the content check, so it fails while any sign is
// draft, lacks its SR-17 record or has a camera-list entry that has not passed. The gallery build is always dev with
// test-only login off and checks nothing.
import { spawnSync } from 'node:child_process';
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

export function buildKindPlugin(): Plugin {
	let kind = buildKind('dev');
	return {
		name: 'build-kind',
		config(_, { mode }) {
			kind = mode === 'gallery' ? 'dev' : buildKind(process.env.FSLQ_BUILD ?? 'dev');
			const remote = remoteConstants(kind, mode === 'gallery' ? { ...process.env, FSLQ_TESTLOGIN: undefined } : process.env);
			return {
				define: {
					__FSLQ_BUILD__: JSON.stringify(kind),
					__FSLQ_SUPABASE_URL__: JSON.stringify(remote.url),
					__FSLQ_SUPABASE_KEY__: JSON.stringify(remote.key),
					__FSLQ_BUILD_NO__: JSON.stringify(remote.buildNo),
					__FSLQ_TESTLOGIN__: JSON.stringify(remote.testLogin)
				}
			};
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
