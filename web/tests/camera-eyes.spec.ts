import { chromium, expect, test, type Page } from '@playwright/test';
// Relative path: Node refuses a package.json import target outside web/ (as offline-fixture.ts does).
import numbers from '../../shared/rules/numbers.json' with { type: 'json' };
import { wasmFiles } from '../vite-plugins/tracker-files.ts';
import { FILE_CAMERA } from './file-camera.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { firstRun, offlineReady } from './offline-fixture.ts';

// The camera owner on Chrome's fake camera (project camera; never the laptop's webcam, and no frame is kept or put
// in a report): it ends the camera in time, the picture is mirrored once, and the tracker files stay for offline
// (S3-15d, FR-50, FR-54, NFR-04, F-280). The fixture page lives in the gallery build, served at 4174.
const PROBE = 'http://localhost:4174/gallery/fixture/EyesProbe';
const OFF_WITHIN = numbers.signCheck.cameraOffWithinMs;

type Probe = { open(): Promise<void>; stopCamera(): void; trackState(): 'live' | 'ended' | 'none' };

async function openCamera(page: Page) {
	await page.goto(PROBE);
	await page.waitForFunction(() => '__eyesProbe' in window);
	await page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.open());
	await expect(page.locator('[data-camera] video')).toHaveCount(1);
	expect(await page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.trackState())).toBe('live');
}

/** Runs `end` in the page and gives the milliseconds until the picture's own track reads ended. */
const msUntilEnded = (page: Page, end: 'stop' | 'pagehide') =>
	page.evaluate(async (how) => {
		// The track is taken from the video, so the check reads the real track, not the camera object's word for it.
		const track = ((document.querySelector('[data-camera] video') as HTMLVideoElement).srcObject as MediaStream).getVideoTracks()[0];
		const t0 = performance.now();
		if (how === 'stop') (window as unknown as { __eyesProbe: Probe }).__eyesProbe.stopCamera();
		else window.dispatchEvent(new Event('pagehide'));
		while (track.readyState !== 'ended' && performance.now() - t0 < 5_000) await new Promise((r) => setTimeout(r, 1));
		return track.readyState === 'ended' ? performance.now() - t0 : Infinity;
	}, end);

test('FR-54 eyes: stop() ends the track within cameraOffWithinMs', async ({ page }) => {
	await openCamera(page);
	const ms = await msUntilEnded(page, 'stop');
	console.log(`Result 15d stop: ${ms.toFixed(1)} ms`);
	expect(ms).toBeLessThan(OFF_WITHIN);
});

test('FR-54 eyes: pagehide ends the track within cameraOffWithinMs', async ({ page }) => {
	await openCamera(page);
	const ms = await msUntilEnded(page, 'pagehide');
	console.log(`Result 15d pagehide: ${ms.toFixed(1)} ms`);
	expect(ms).toBeLessThan(OFF_WITHIN);
	expect(await page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.trackState())).toBe('none');
});

test('FR-54 eyes: a revoked permission ends the track within cameraOffWithinMs', async () => {
	// Its own Chrome, without the project's --use-fake-ui-for-media-stream: that flag answers every camera prompt yes,
	// so a cleared permission never reaches the page (S3-01 Result 14 measured the revoke without it).
	const browser = await chromium.launch({ channel: 'chrome', args: FILE_CAMERA });
	try {
		const context = await browser.newContext({ permissions: ['camera'] });
		const page = await context.newPage();
		await openCamera(page);
		const t0 = performance.now();
		await context.clearPermissions();
		await page.waitForFunction(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.trackState() !== 'live', null, { polling: 'raf', timeout: 5_000 });
		const ms = performance.now() - t0;
		console.log(`Result 15d revoke: ${ms.toFixed(1)} ms`);
		expect(ms).toBeLessThan(OFF_WITHIN);
	} finally {
		await browser.close();
	}
});

test('FR-50 eyes: the live picture is mirrored once inside the camera frame', async ({ page }) => {
	await openCamera(page);
	const mirrored = await page.evaluate(() => {
		let count = 0;
		for (let el: Element | null = document.querySelector('[data-camera] video'); el; el = el.parentElement) {
			if (getComputedStyle(el).transform === 'matrix(-1, 0, 0, 1, 0, 0)') count++;
			if (el.matches('[data-camera]')) break;
		}
		return count;
	});
	expect(mirrored).toBe(1);
});

test('FR-43 NFR-04 eyes: after the first lesson the model and the wasm are saved and still load offline', async ({ page, context, baseURL }) => {
	// The precache saves every file of the site, the tracker's among them, before it reports done.
	test.slow();
	const otherHosts = await blockOtherHosts(context, baseURL!);
	await firstRun(page);
	await offlineReady(page);
	const saved = await page.evaluate(async () => (await (await caches.open('media-v1')).keys()).map((r) => new URL(r.url).pathname));
	const models = saved.filter((p) => /^\/models\/hand_landmarker\.[0-9a-f]{12}\.task$/.test(p));
	expect(models, 'one hand model in media-v1').toHaveLength(1);
	const wasm = wasmFiles().map((f) => `/${f}`);
	for (const file of wasm) expect(saved, `${file} in media-v1`).toContain(file);
	await context.setOffline(true);
	await page.reload();
	for (const address of [...models, ...wasm]) {
		const answer = await page.evaluate(async (a) => {
			const r = await fetch(a);
			return { status: r.status, size: (await r.arrayBuffer()).byteLength };
		}, address);
		expect(answer.status, address).toBe(200);
		expect(answer.size, address).toBeGreaterThan(0);
	}
	expect(otherHosts, 'other hosts').toEqual([]);
});
