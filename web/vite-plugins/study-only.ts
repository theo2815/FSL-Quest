// Study-only wall (S3-07c, FR-129, F-252, F-281): outside FSLQ_BUILD=study, imports of the recorder, test mode
// and the accuracy store are replaced by an empty component stub so none of their code enters dev, normal or a non-study gallery build.
import { dirname, posix, resolve } from 'node:path';
import type { Plugin } from 'vite';
import { buildKind } from '../src/lib/data/buildKind.ts';

const STUB_ID = '\0study-only-stub';
const STUB_SOURCE = 'export default function StudyOnlyStub() {}';
const STUDY_IMPORT = /^#lib\/(features\/(accuracytest|recorder)(?:\/|$)|data\/accuracy(?:\.ts)?$)/i;
const STUDY_PATH = /(^|\/)src\/lib\/(features\/(accuracytest|recorder)(?:\/|$)|data\/accuracy(?:\.ts)?$)/i;

function stripQuery(id: string): string {
	// Skip index 0 so subpath imports starting with "#lib/" keep their leading "#".
	const cut = id.slice(1).search(/[?#]/);
	return (cut === -1 ? id : id.slice(0, cut + 1)).replaceAll('\\', '/');
}

function isStudyTarget(source: string, importer?: string): boolean {
	const clean = stripQuery(source);
	if (clean.startsWith('#lib/')) {
		const norm = '#lib/' + posix.normalize(clean.slice('#lib/'.length));
		return STUDY_IMPORT.test(norm);
	}
	if (clean.startsWith('/') || /^[a-z]:\//i.test(clean)) {
		return STUDY_PATH.test(posix.normalize(clean));
	}
	if (importer && clean.startsWith('.')) {
		const resolved = resolve(dirname(stripQuery(importer)), clean).replaceAll('\\', '/');
		return STUDY_PATH.test(resolved);
	}
	return false;
}

export function studyOnlyPlugin(): Plugin {
	let kind = buildKind('dev');
	return {
		name: 'study-only',
		// Run before Vite's resolver so #lib/... imports of existing study files are stubbed before resolving to disk.
		enforce: 'pre',
		config(_, { command, mode }) {
			// A Vitest run ships nothing, so the study files' own unit tests see them (S3-20a). VITEST keeps `vite dev --mode test` walled.
			if (command === 'serve' && mode === 'test' && process.env.VITEST) kind = 'study';
			// A gallery build holds study samples only when asked for one (S3-20b); the gallery is never deployed.
			else kind = mode === 'gallery' ? (process.env.FSLQ_BUILD === 'study' ? 'study' : 'dev') : buildKind(process.env.FSLQ_BUILD ?? 'dev');
			if (kind === 'study') return;
			return { build: { rollupOptions: { shimMissingExports: true } } };
		},
		resolveId(source, importer) {
			if (kind !== 'study' && isStudyTarget(source, importer)) return STUB_ID;
		},
		load(id) {
			if (id === STUB_ID) return STUB_SOURCE;
			if (kind !== 'study' && STUDY_PATH.test(posix.normalize(stripQuery(id)))) {
				throw new Error(`study-only: refused to load study-only module "${id}" in a ${kind} build`);
			}
		}
	};
}
