import { defineConfig } from '@playwright/test';

export default defineConfig({
	testDir: 'tests',
	// line for people; the JSON file is what tools/verify.py reads (one PASS or FAIL line per check).
	reporter: [['line'], ['json', { outputFile: 'test-results/results.json' }]],
	// The Chrome already on the laptop: no browser is downloaded. A failed test leaves a picture in test-results/,
	// which CI keeps (.github/workflows/checks.yml).
	use: { channel: 'chrome', screenshot: 'only-on-failure' },
	// Started one after the other, in this order: the two builds share .svelte-kit, so the gallery is built first and
	// served from its finished files, then the release site is built and previewed.
	webServer: [
		// The gallery build (UB-05).
		{ command: 'npm run build:gallery && npm run preview:gallery', port: 4174 },
		// The built site, served as static files the way it ships.
		{ command: 'npm run build && npm run preview', port: 4173 }
	],
	projects: [
		{ name: 'shell', testMatch: 'shell.spec.ts', use: { baseURL: 'http://localhost:4173' } },
		{ name: 'gallery', testMatch: ['gallery.spec.ts', 'bao-lesson.spec.ts'], use: { baseURL: 'http://localhost:4174' } }
	]
});
