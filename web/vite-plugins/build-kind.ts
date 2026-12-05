// The kind of build (S2-16, FR-21, F-014): FSLQ_BUILD is dev (the default), study or normal, compiled in as
// __FSLQ_BUILD__. A normal build first runs the content check, so it fails while any sign is draft, lacks its SR-17
// record or has a camera-list entry that has not passed. The gallery build is always dev and checks nothing.
import { spawnSync } from 'node:child_process';
import type { Plugin } from 'vite';
import { buildKind } from '../src/lib/data/buildKind.ts';

export function buildKindPlugin(): Plugin {
	let kind = buildKind('dev');
	return {
		name: 'build-kind',
		config(_, { mode }) {
			kind = mode === 'gallery' ? 'dev' : buildKind(process.env.FSLQ_BUILD ?? 'dev');
			return { define: { __FSLQ_BUILD__: JSON.stringify(kind) } };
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
