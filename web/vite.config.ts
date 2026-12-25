import { defineConfig } from 'vitest/config';
import adapter from '@sveltejs/adapter-static';
import { sveltekit } from '@sveltejs/kit/vite';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { buildKindPlugin } from './vite-plugins/build-kind.ts';
import { sharedFiles } from './vite-plugins/shared-files.ts';
import { studyOnlyPlugin } from './vite-plugins/study-only.ts';
import { testPagePlugin } from './vite-plugins/test-page.ts';
import { trackerFiles, wasmDir, wasmFiles, wasmServerEntries } from './vite-plugins/tracker-files.ts';

// `vite --mode gallery` builds the gallery (UB-05); every other mode leaves it out (src/routes/gallery/).
// `vite preview --mode gallery-files` serves the built gallery as plain files, so the release build can reuse
// .svelte-kit afterwards (a per-mode SvelteKit outDir does not work: prerendering still writes to .svelte-kit).
// `vite preview --mode camera-files` serves the camera test build from build-camera/ with 200.html as its SPA fallback
// for non-prerendered ID routes (such as /lesson/lesson-alphabet-1).
export default defineConfig(({ mode }) =>
	mode === 'gallery-files'
		? { build: { outDir: 'build-gallery' } }
		: mode === 'camera-files'
			? {
					build: { outDir: 'build-camera' },
					appType: 'mpa',
					plugins: [
						{
							name: 'camera-fallback-page',
							configurePreviewServer(server) {
								const fallback = readFileSync(resolve(server.config.root, 'build-camera/200.html'));
								return () => {
									server.middlewares.use((req, res, next) => {
										if (req.method === 'GET' && req.headers.accept?.includes('text/html')) {
											res.setHeader('Content-Type', 'text/html');
											res.end(fallback);
											return;
										}
										next();
									});
								};
							}
						}
					]
				}
			: ({
	plugins: [
		// FSLQ_BUILD: dev, study or normal; a normal build fails on content that is not reviewed (S2-16).
		buildKindPlugin(),
		// FSLQ_BUILD=study only: the recorder and test mode are left out of every other build (F-252, F-281).
		studyOnlyPlugin(),
		// The Sign Check test page is left out of a normal build (sign-check-test-page).
		testPagePlugin(),
		// SvelteKit's preview serves its own output, not build/, so it has no 200.html; the host serves build/200.html,
		// and the service worker installs it (S2-09).
		{
			name: 'preview-fallback-page',
			configurePreviewServer(server) {
				server.middlewares.use('/200.html', (_req, res) => {
					res.setHeader('Content-Type', 'text/html');
					res.end(readFileSync(resolve(server.config.root, 'build/200.html')));
				});
			}
		},
		sveltekit({
			compilerOptions: {
				// Force runes mode for the project, except for libraries. Can be removed in svelte 6.
				runes: ({ filename }) =>
					filename.split(/[/\\]/).includes('node_modules') ? undefined : true
			},
			// Static files only, no server at request time (web/AGENTS.md). The gallery build has its own folder.
			// 200.html opens an address that carries an ID, which has no page of its own (S2-09). The gallery gets one too:
			// its service worker installs 200.html, and without it adapter-static refuses the ID route.
			adapter: adapter({ pages: mode === 'gallery' ? 'build-gallery' : mode === 'camera' ? 'build-camera' : 'build', fallback: '200.html' }),
			// The page's own scripts only, by hash; every other directive is in static/_headers, which the host sends (S2-32).
			csp: { mode: 'hash', directives: { 'script-src': ['self'] } },
			prerender: {
				// Outside the gallery build the gallery route has no pages; any other unseen route still fails.
				handleUnseenRoutes: ({ routes, message }) => {
					if (routes.some((route) => route !== '/gallery/[...path]')) throw new Error(message);
				}
			}
		}),
		// shared/media and shared/models, and the tracker's wasm files, into the built site (F-045, F-272).
		sharedFiles({ wasmDir: wasmDir(), extraFiles: wasmFiles(), extraAssets: wasmServerEntries() }),
		trackerFiles()
	],
	// shared/ is read from its own folder, never copied (code-structure § 2). Keep Vite's default deny list and block
	// local secrets, recordings, and skipped shared metadata from /@fs/ in dev --host (F-438, SR-17).
	server: {
		fs: {
			allow: ['../shared'],
			deny: [
				'.env',
				'.env.*',
				'*.{crt,pem,key,p12,pfx,cer,der}',
				'.npmrc',
				'.yarnrc.yml',
				'**/.git/**',
				'.dev.vars',
				'.dev.vars.*',
				'*.[hH][cC]',
				'**/[rR]ecordings/**',
				'**/shared/media/list.json',
				'**/shared/models/list.json',
				'**/shared/media/README*',
				'**/shared/models/README*',
				'**/shared/media/.gitkeep',
				'**/shared/models/.gitkeep'
			]
		}
	},
	test: {
		expect: { requireAssertions: true },
		include: ['src/**/*.{test,spec}.{js,ts}', 'vite-plugins/**/*.test.ts']
	}
	})
);
