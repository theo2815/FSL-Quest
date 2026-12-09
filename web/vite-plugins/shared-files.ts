// Carries shared/media and shared/models into the built site as media/<path> and models/<path> (F-045):
// a video or a model file is not an import, so without this it would be missing from the build.
import { existsSync, lstatSync, readdirSync, readFileSync } from 'node:fs';
import { basename, extname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { Connect, Plugin } from 'vite';

const FOLDERS = ['media', 'models'];
const SAVED_FILES_ID = 'virtual:fslq-saved-files';
const RESOLVED_SAVED_FILES_ID = `\0${SAVED_FILES_ID}`;
// .gitkeep and READMEs are repo notes; list.json is the size list (S2-31b), not site content.
const skipped = (name: string) => name === '.gitkeep' || name.startsWith('README') || name === 'list.json';
const MIME: Record<string, string> = {
	'.webp': 'image/webp',
	'.jpg': 'image/jpeg',
	'.jpeg': 'image/jpeg',
	'.json': 'application/json',
	'.wasm': 'application/wasm',
	'.js': 'text/javascript',
	'.mjs': 'text/javascript'
};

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

/** Serves allowlisted /media/* and /models/* in dev from an exact Map built by listShared (F-412, F-438). */
export function createSharedMiddleware(root: string): Connect.NextHandleFunction {
	const allow = new Map(listShared(root).map((f) => [`/${f.to}`, f.from]));
	return (req, res, next) => {
		const raw = req.url ?? '';
		// Inspect the raw prefix before dot-segment or percent decoding so traversal attempts never fall through to next().
		if (!/^\/(media|models)\//i.test(raw)) {
			next();
			return;
		}
		if (req.method !== 'GET' && req.method !== 'HEAD') {
			res.statusCode = 405;
			res.setHeader('Allow', 'GET, HEAD');
			res.end();
			return;
		}
		const cut = raw.search(/[?#]/);
		const rawPath = cut === -1 ? raw : raw.slice(0, cut);
		let decoded: string;
		try {
			decoded = decodeURIComponent(rawPath);
		} catch {
			res.statusCode = 400;
			res.end();
			return;
		}
		const file = allow.get(decoded);
		if (!file) {
			res.statusCode = 404;
			res.end();
			return;
		}
		let body: Buffer;
		try {
			if (lstatSync(file).isSymbolicLink()) {
				res.statusCode = 404;
				res.end();
				return;
			}
			body = readFileSync(file);
		} catch {
			res.statusCode = 404;
			res.end();
			return;
		}
		res.statusCode = 200;
		res.setHeader('Content-Type', MIME[extname(file).toLowerCase()] ?? 'application/octet-stream');
		res.setHeader('Content-Length', body.length);
		res.setHeader('X-Content-Type-Options', 'nosniff');
		res.end(req.method === 'HEAD' ? undefined : body);
	};
}

/** Relative media/ paths (no leading slash) for service-worker precaching, plus any caller-provided extra paths (F-413, F-291). */
export function savedFiles(root: string, extra: readonly string[] = []): string[] {
	return [
		...listShared(root)
			.filter((f) => f.to.startsWith('media/'))
			.map((f) => f.to)
			.sort(),
		...extra
	];
}

export function sharedFiles(options?: { root?: string }): Plugin {
	const root = options?.root ?? fileURLToPath(new URL('../../shared', import.meta.url));
	return {
		name: 'fsl-shared-files',
		resolveId(id) {
			if (id === SAVED_FILES_ID) return RESOLVED_SAVED_FILES_ID;
		},
		load(id) {
			if (id === RESOLVED_SAVED_FILES_ID) return `export default ${JSON.stringify(savedFiles(root))};`;
		},
		configureServer(server) {
			server.middlewares.use(createSharedMiddleware(root));
		},
		generateBundle() {
			if (this.environment.name !== 'client') return;
			for (const f of listShared(root)) this.emitFile({ type: 'asset', fileName: f.to, source: readFileSync(f.from) });
		}
	};
}
