// Carries shared/media and shared/models into the built site as media/<path> and models/<path> (F-045):
// a video or a model file is not an import, so without this it would be missing from the build.
import { existsSync, lstatSync, readdirSync, readFileSync } from 'node:fs';
import { basename, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { Plugin } from 'vite';

const FOLDERS = ['media', 'models'];
// .gitkeep and READMEs are repo notes; list.json is the size list (S2-31b), not site content.
const skipped = (name: string) => name === '.gitkeep' || name.startsWith('README') || name === 'list.json';

/** Every file to carry, from the shared/ folder at root. Throws on a recording: personal data never enters a build (SR-17). */
export function listShared(root: string): { from: string; to: string }[] {
	return FOLDERS.flatMap((folder) => {
		const dir = join(root, folder);
		if (!existsSync(dir)) return [];
		return readdirSync(dir, { recursive: true, encoding: 'utf8' }).flatMap((entry) => {
			const from = join(dir, entry);
			const rel = `${folder}/${entry.replaceAll('\\', '/')}`;
			const stat = lstatSync(from);
			// A link could carry any file from outside, recordings included.
			if (stat.isSymbolicLink()) throw new Error(`shared-files: a link may never enter a build: shared/${rel}`);
			if (!stat.isFile()) return [];
			const lower = rel.toLowerCase();
			if (lower.endsWith('.hc') || lower.split('/').includes('recordings'))
				throw new Error(`shared-files: a recording may never enter a build: shared/${rel}`);
			return skipped(basename(rel)) ? [] : [{ from, to: rel }];
		});
	});
}

export function sharedFiles(): Plugin {
	const root = fileURLToPath(new URL('../../shared', import.meta.url));
	return {
		name: 'fsl-shared-files',
		apply: 'build',
		applyToEnvironment: (env) => env.name === 'client',
		generateBundle() {
			for (const f of listShared(root)) this.emitFile({ type: 'asset', fileName: f.to, source: readFileSync(f.from) });
		}
	};
}
