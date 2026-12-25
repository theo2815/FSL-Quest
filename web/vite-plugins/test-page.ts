// The wall of the Sign Check test page (sign-check-test-page): a normal build holds none of its feature folder, so
// neither its code nor its words. It stands beside the study-only wall (study-only.ts) and changes nothing of it: that
// one refuses every build but study, this one lets dev in too, since the preview site is a dev build (deploy.yml).
import type { Plugin } from 'vite';
import { buildKind } from '../src/lib/data/buildKind.ts';

// By the file that is loaded, not by the import's spelling, so no way of writing the import gets past it.
const TEST_PAGE = /\/src\/lib\/features\/signchecktest\//i;

export function testPagePlugin(): Plugin {
	let normal = false;
	return {
		name: 'test-page',
		enforce: 'pre',
		config(_, { mode }) {
			// The gallery build is always dev (build-kind.ts).
			normal = mode !== 'gallery' && buildKind(process.env.FSLQ_BUILD ?? 'dev') === 'normal';
		},
		load(id) {
			// An empty module, or an empty component for a .svelte file.
			if (normal && TEST_PAGE.test(id.replaceAll('\\', '/'))) return '';
		}
	};
}
