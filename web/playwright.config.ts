import { defineConfig } from '@playwright/test';

export default defineConfig({
	testDir: 'tests',
	// The built site, served as static files the way it ships.
	webServer: { command: 'npm run build && npm run preview', port: 4173 },
	// The Chrome already on the laptop: no browser is downloaded.
	use: { baseURL: 'http://localhost:4173', channel: 'chrome' }
});
