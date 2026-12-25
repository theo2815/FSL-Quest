import { defineConfig } from '@playwright/test';
import { FILE_CAMERA } from './tests/file-camera.ts';

// The live site's address (S2-34): when it is set, the project deployed exists and nothing is built or served here.
const deployUrl = process.env.DEPLOY_URL;
// Pilot mode (S4-03): when FSLQ_TESTLOGIN=1, only the pilot spec runs against a test-login release build.
const pilot = process.env.FSLQ_TESTLOGIN === '1';

export default defineConfig({
	testDir: 'tests',
	// Each test opens its own page, so the tests of one file may run side by side, and CI's shards split them by test,
	// not by file (gallery.spec.ts holds almost all of them; .github/workflows/checks.yml, UB-11d).
	fullyParallel: true,
	// On the laptop 2 browsers at a time: the default, half the cores, timed the gallery tests out (owner, 2026-12-08).
	// Each CI machine sets its own (checks.yml passes --workers=4, one per core).
	workers: process.env.CI ? undefined : 2,
	// line for people; the JSON file is what tools/verify.py reads (one PASS or FAIL line per check).
	reporter: [['line'], ['json', { outputFile: 'test-results/results.json' }]],
	// The Chrome already on the laptop: no browser is downloaded. A failed test leaves a picture in test-results/,
	// which CI keeps (.github/workflows/checks.yml).
	use: { channel: 'chrome', screenshot: 'only-on-failure' },
	// Started one after the other, in this order: three builds share .svelte-kit, so gallery and camera are built first
	// and served from their finished static folders, then app is built last so SvelteKit's preview serves .svelte-kit
	// intact.
	webServer: pilot
		? { command: 'npm run build && npm run preview', port: 4173 }
		: deployUrl
			? undefined
			: [
					// The gallery build (UB-05).
					{ command: 'npm run build:gallery && npm run preview:gallery', port: 4174 },
					// The camera test build (S3-09c): stand-in checker and draft camera-list fixture.
					{
						command: 'npm run build:camera && npm run preview:camera',
						port: 4175,
						// A study build, so accuracy-no-live.spec.ts sees the real Accuracy Test screen (LH-2); dev and study differ
						// only in the study-only code being there (vite-plugins/study-only.ts).
						env: { FSLQ_CHECKER: 'standin', FSLQ_CAMERA_LIST: 'tests/fixtures/camera-list.json', FSLQ_BUILD: 'study' }
					},
					// The built site, served as static files the way it ships.
					{ command: 'npm run build && npm run preview', port: 4173 }
				],
	projects: pilot
		? [{ name: 'pilot', testMatch: 'pilot-send.spec.ts', use: { baseURL: 'http://localhost:4173', serviceWorkers: 'block' } }]
		: [
				{ name: 'shell', testMatch: ['shell.spec.ts', 'addresses.spec.ts'], use: { baseURL: 'http://localhost:4173' } },
				// The real app, played as a guest (S2-10b).
				{ name: 'app', testMatch: ['lesson1.spec.ts', 'first-open.spec.ts', 'home.spec.ts', 'challenge.spec.ts', 'practice.spec.ts', 'install.spec.ts', 'offline.spec.ts', 'guest-run.spec.ts', 'store-failed.spec.ts'], use: { baseURL: 'http://localhost:4173' } },
				{ name: 'gallery', testMatch: ['gallery.spec.ts', 'bao-lesson.spec.ts', 'bao-screens.spec.ts', 'island-map.spec.ts', 'flows.spec.ts'], use: { baseURL: 'http://localhost:4174' } },
				{
					name: 'camera',
					testMatch: ['camera*.spec.ts', 'accuracy-no-live.spec.ts', 'm3-exit.spec.ts'],
					use: {
						baseURL: 'http://localhost:4175',
						permissions: ['camera'],
						launchOptions: { args: [...FILE_CAMERA, '--use-fake-ui-for-media-stream'] }
					}
				},
				// The live site (S2-34): over the internet, so a slow answer gets two more tries.
				...(deployUrl ? [{ name: 'deployed', testMatch: 'deployed.spec.ts', retries: 2, use: { baseURL: deployUrl } }] : [])
			]
});
