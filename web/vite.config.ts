import { defineConfig } from 'vitest/config';
import adapter from '@sveltejs/adapter-static';
import { sveltekit } from '@sveltejs/kit/vite';
import { sharedFiles } from './vite-plugins/shared-files.ts';

// `vite --mode gallery` builds the gallery (UB-05); every other mode leaves it out (src/routes/gallery/).
// `vite preview --mode gallery-files` serves the built gallery as plain files, so the release build can reuse
// .svelte-kit afterwards (a per-mode SvelteKit outDir does not work: prerendering still writes to .svelte-kit).
export default defineConfig(({ mode }) => mode === 'gallery-files' ? { build: { outDir: 'build-gallery' } } : ({
	plugins: [
		sveltekit({
			compilerOptions: {
				// Force runes mode for the project, except for libraries. Can be removed in svelte 6.
				runes: ({ filename }) =>
					filename.split(/[/\\]/).includes('node_modules') ? undefined : true
			},
			// Static files only, no server at request time (web/AGENTS.md). The gallery build has its own folder.
			adapter: adapter({ pages: mode === 'gallery' ? 'build-gallery' : 'build' }),
			prerender: {
				// Outside the gallery build the gallery route has no pages; any other unseen route still fails.
				handleUnseenRoutes: ({ routes, message }) => {
					if (routes.some((route) => route !== '/gallery/[...path]')) throw new Error(message);
				}
			}
		}),
		// shared/media and shared/models into the built site (F-045).
		sharedFiles()
	],
	// shared/ is read from its own folder, never copied (code-structure § 2).
	server: { fs: { allow: ['../shared'] } },
	test: {
		expect: { requireAssertions: true },
		include: ['src/**/*.{test,spec}.{js,ts}', 'vite-plugins/**/*.test.ts']
	}
}));
