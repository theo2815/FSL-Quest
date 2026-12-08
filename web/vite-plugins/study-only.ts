// Study-only wall (S3-07c, FR-129, F-252, F-281): outside FSLQ_BUILD=study, imports of the recorder, test mode
// and the accuracy store are replaced by an empty component stub so none of their code enters dev, gallery or normal builds.
import { dirname, resolve } from 'node:path';
import type { Plugin } from 'vite';
import { buildKind } from '../src/lib/data/buildKind.ts';

const STUB_ID = '\0study-only-stub';
const STUB_SOURCE = 'export default function StudyOnlyStub() {}';
const STUDY_IMPORT = /^#lib\/(features\/(accuracytest|recorder)\/|data\/accuracy\.ts$)/;
const STUDY_PATH = /(^|\/)src\/lib\/(features\/(accuracytest|recorder)\/|data\/accuracy\.ts$)/;

function stripQuery(id: string): string {
	// Skip index 0 so subpath imports starting with "#lib/" keep their leading "#".
	const cut = id.slice(1).search(/[?#]/);
	return (cut === -1 ? id : id.slice(0, cut + 1)).replaceAll('\\', '/');
}

export function studyOnlyPlugin(): Plugin {
	let kind = buildKind('dev');
	return {
		name: 'study-only',
		// Run before Vite's resolver so #lib/... imports of existing study files are stubbed before resolving to disk.
		enforce: 'pre',
		config(_, { mode }) {
			kind = mode === 'gallery' ? 'dev' : buildKind(process.env.FSLQ_BUILD ?? 'dev');
			if (kind === 'study') return;
			return { build: { rollupOptions: { shimMissingExports: true } } };
		},
		resolveId(source, importer) {
			if (kind === 'study') return;
			const clean = stripQuery(source);
			if (STUDY_IMPORT.test(clean)) return STUB_ID;
			if (clean.startsWith('/') && STUDY_PATH.test(clean)) return STUB_ID;
			if (importer && clean.startsWith('.')) {
				const resolved = resolve(dirname(stripQuery(importer)), clean).replaceAll('\\', '/');
				if (STUDY_PATH.test(resolved)) return STUB_ID;
			}
		},
		load(id) {
			if (id === STUB_ID) return STUB_SOURCE;
		}
	};
}
