import { spawnSync } from 'node:child_process';
import { join } from 'node:path';
import { expect, test, type Browser } from '@playwright/test';

// Frames a second with the live feed open (LH-9, NFR-07, F-463): the real checker, its live feed and the skeleton mounted
// on Chrome's fake camera (project camera; never the laptop's webcam, and no frame is kept). The count is the eyes' own
// (framesHanded). The fake camera shows no hand, so the skeleton has nothing to draw: this counts the tracker and the
// feed, not the drawing. 15 is NFR-07's figure, held on the laptop only; on CI's shared machines the bar is that frames
// come at all. Never the reference phone (LH-O1).
const PROBE = 'http://localhost:4174/gallery/fixture/LiveProbe';
const SPAN_MS = 5_000;
const AT_LEAST = process.env.CI ? 1 : 15;

/** Windows slows this Chrome, which has no window, by up to 5 times when it likes; a learner's Chrome is in front. */
async function fullSpeed(browser: Browser) {
	if (process.platform !== 'win32') return;
	const { processInfo } = await (await browser.newBrowserCDPSession()).send('SystemInfo.getProcessInfo');
	const p = spawnSync('python', ['-X', 'utf8', join(import.meta.dirname, 'full-speed.py'), ...processInfo.map((x) => String(x.id))], { encoding: 'utf-8' });
	expect(p.status, `full-speed.py: ${p.stderr}`).toBe(0);
}

type Probe = { start(): Promise<void>; handed(): number };

test('NFR-07 live feed: the checker gets 15 frames a second or more with the feed open and the skeleton mounted', async ({ page, browser }) => {
	test.slow();
	await page.goto(PROBE);
	await page.waitForFunction(() => '__liveProbe' in window);
	await page.evaluate(() => (window as unknown as { __liveProbe: Probe }).__liveProbe.start());
	await expect(page.locator('[data-camera] canvas')).toHaveCount(1);
	// The first frames warm the tracker up: count from the first frame handed over. No frame in 10 s is its own failure.
	await page.waitForFunction(() => (window as unknown as { __liveProbe: Probe }).__liveProbe.handed() > 0, null, { timeout: 10_000 });
	// Now, not sooner: Chrome's camera process starts with the camera.
	await fullSpeed(browser);
	const fps = await page.evaluate(async (span) => {
		const probe = (window as unknown as { __liveProbe: Probe }).__liveProbe;
		const [n0, s0] = [probe.handed(), performance.now()];
		await new Promise((r) => setTimeout(r, span));
		return ((probe.handed() - n0) * 1000) / (performance.now() - s0);
	}, SPAN_MS);
	console.log(`Result LH-9 frames a second: ${fps.toFixed(1)}`);
	expect(fps).toBeGreaterThanOrEqual(AT_LEAST);
});
