// Carries shared/media and shared/models into the built site as media/<path> and models/<path> (F-045):
// a video or a model file is not an import, so without this it would be missing from the build.
// A models file is saved under its content hash, so a changed file is a new address (F-255).
import { createHash } from 'node:crypto';
import { existsSync, lstatSync, readdirSync, readFileSync } from 'node:fs';
import { basename, extname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { Connect, Plugin } from 'vite';

const FOLDERS = ['media', 'models'];
const SAVED_FILES_ID = 'virtual:fslq-saved-files';
const RESOLVED_SAVED_FILES_ID = `\0${SAVED_FILES_ID}`;
const MODELS_ID = 'virtual:fslq-models';
const RESOLVED_MODELS_ID = `\0${MODELS_ID}`;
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

export type ExtraAsset = { url: string; from: string; contentType: string };

/** A models/ file's saved name: models/<stem>.<first 12 hex of the sha256 of its bytes>.<ext>; any other name is kept. */
export function hashedName(rel: string, bytes: Uint8Array | string): string {
	if (!rel.startsWith('models/')) return rel;
	const hex = createHash('sha256').update(bytes).digest('hex').slice(0, 12);
	const ext = extname(rel);
	return `${rel.slice(0, rel.length - ext.length)}.${hex}${ext}`;
}

/** Every models/ file under its hashed address (with a leading slash) and the file it comes from. */
export function modelFiles(root: string): { url: string; from: string }[] {
	return listShared(root)
		.filter((f) => f.to.startsWith('models/'))
		.map((f) => ({ url: `/${hashedName(f.to, readFileSync(f.from))}`, from: f.from }));
}

/** The addresses virtual:fslq-models gives the app: '' for a file that is not there. */
export function modelUrls(root: string, wasmDir = ''): { checker: string; hand: string; wasmDir: string } {
	const files = modelFiles(root);
	const url = (rel: string) => files.find((f) => f.from === join(root, rel))?.url ?? '';
	return { checker: url('models/checker.json'), hand: url('models/hand_landmarker.task'), wasmDir };
}

/** Serves allowlisted /media/*, hashed /models/* and the given extra files in dev from an exact Map (F-412, F-438). */
export function createSharedMiddleware(root: string, extraAssets: readonly ExtraAsset[] = []): Connect.NextHandleFunction {
	const typeOf = (file: string) => MIME[extname(file).toLowerCase()] ?? 'application/octet-stream';
	const build = () =>
		new Map<string, { from: string; contentType: string }>([
			...listShared(root)
				.filter((f) => f.to.startsWith('media/'))
				.map((f) => [`/${f.to}`, { from: f.from, contentType: typeOf(f.from) }] as const),
			...modelFiles(root).map((f) => [f.url, { from: f.from, contentType: typeOf(f.from) }] as const),
			...extraAssets.map((a) => [a.url, { from: a.from, contentType: a.contentType }] as const)
		]);
	let allow = build();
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
		let hit = allow.get(decoded);
		// A models file changed while the server runs has a new hashed name: build the Map again, so the old name stops answering.
		if (!hit && decoded.startsWith('/models/')) {
			allow = build();
			hit = allow.get(decoded);
		}
		if (!hit) {
			res.statusCode = 404;
			res.end();
			return;
		}
		let body: Buffer;
		try {
			if (lstatSync(hit.from).isSymbolicLink()) {
				res.statusCode = 404;
				res.end();
				return;
			}
			body = readFileSync(hit.from);
		} catch {
			res.statusCode = 404;
			res.end();
			return;
		}
		res.statusCode = 200;
		res.setHeader('Content-Type', hit.contentType);
		res.setHeader('Content-Length', body.length);
		res.setHeader('X-Content-Type-Options', 'nosniff');
		res.end(req.method === 'HEAD' ? undefined : body);
	};
}

/** Every carried file's saved name (no leading slash; hashed for models) for service-worker precaching, then extra (F-413, F-291). */
export function savedFiles(root: string, extra: readonly string[] = []): string[] {
	return [...listShared(root).map((f) => hashedName(f.to, readFileSync(f.from))).sort(), ...extra];
}

export function sharedFiles(
	options: { root?: string; wasmDir?: string; extraFiles?: readonly string[]; extraAssets?: readonly ExtraAsset[] } = {}
): Plugin {
	const root = options.root ?? fileURLToPath(new URL('../../shared', import.meta.url));
	return {
		name: 'fsl-shared-files',
		resolveId(id) {
			if (id === SAVED_FILES_ID) return RESOLVED_SAVED_FILES_ID;
			if (id === MODELS_ID) return RESOLVED_MODELS_ID;
		},
		load(id) {
			// Both lists name models by their hash, so a changed models file loads them again in dev.
			// shortcut: a models file added while npm run dev runs is seen after a restart; watch the folder if that gets in the way.
			if (id === RESOLVED_SAVED_FILES_ID || id === RESOLVED_MODELS_ID) for (const f of modelFiles(root)) this.addWatchFile(f.from);
			if (id === RESOLVED_SAVED_FILES_ID) return `export default ${JSON.stringify(savedFiles(root, options.extraFiles))};`;
			if (id === RESOLVED_MODELS_ID) return `export default ${JSON.stringify(modelUrls(root, options.wasmDir))};`;
		},
		configureServer(server) {
			server.middlewares.use(createSharedMiddleware(root, options.extraAssets));
		},
		generateBundle() {
			if (this.environment.name !== 'client') return;
			for (const f of listShared(root)) {
				const source = readFileSync(f.from);
				this.emitFile({ type: 'asset', fileName: hashedName(f.to, source), source });
			}
		}
	};
}
