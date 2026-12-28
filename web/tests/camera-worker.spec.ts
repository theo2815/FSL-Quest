import { chromium, expect, test, type Page } from '@playwright/test';
import { FILE_CAMERA } from './file-camera.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { sendPolicy, violations } from './headers-fixture.ts';

// The tracker worker on Chrome's fake camera (project camera): never the laptop's webcam, and no frame is kept.
// The probe page lives in the gallery build, which the config serves at 4174 (S3-15c, FR-42, NFR-20, F-290).
// Playwright's context request events and routes see the worker's own requests (checked in S3-15c; the S3-01 trial
// saw none with page.route), so blockOtherHosts lists and aborts them.
const GALLERY = 'http://localhost:4174';
const PROBE = `${GALLERY}/gallery/fixture/EyesProbe`;

type Probe = { start(): Promise<void>; stop(): void; frames: { hands: unknown[]; light: number }[] };

async function openProbe(page: Page) {
	await page.goto(PROBE);
	await page.waitForFunction(() => '__eyesProbe' in window);
}

const start = (page: Page) => page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.start());
const stop = (page: Page) => page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.stop());

test("NFR-20 worker: the tracker worker and the wasm load under the worker's header block with no policy violation, and a fake-device frame holds no hand", async ({
	page,
	context
}) => {
	await sendPolicy(context, GALLERY);
	await openProbe(page);
	await start(page);
	expect(await violations(page)).toEqual([]);
	await expect
		.poll(() => page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.frames.some((f) => f.hands.length === 0 && f.light > 0 && f.light < 1)), {
			timeout: 10_000
		})
		.toBe(true);
	await stop(page);
});

test('FR-42 worker: with the header policy, a run and its close send no request to another host that was not refused', async ({ page, context }) => {
	// The last route added runs first: sendPolicy dresses the own answers and passes the rest on to this count, which
	// aborts them (it stands in for blockOtherHosts, whose own-host continue() would skip sendPolicy). A request the
	// policy refuses never reaches a route, so the count holds only requests that got past the policy.
	const reached: string[] = [];
	await context.route(
		(url) => url.host !== new URL(GALLERY).host,
		(route) => (reached.push(`${route.request().method()} ${route.request().url()}`), route.abort('blockedbyclient'))
	);
	await sendPolicy(context, GALLERY);
	await openProbe(page);
	await start(page);
	await page.waitForTimeout(3_000);
	await stop(page);
	await page.waitForTimeout(2_000);
	expect(reached, 'requests to another host that got past the policy').toEqual([]);
});

test('FR-42 worker: with no policy at all the tracker\'s close sends no request to another host', async ({ page, context }) => {
	// No sendPolicy, as on a plain `vite preview`: the guard inside the worker is the only wall. The watches below
	// only record and abort, as a safety net; the library posts its statistics on close, so no 60-second wait.
	const otherHosts = await blockOtherHosts(context, GALLERY);
	await openProbe(page);
	await start(page);
	await page.waitForTimeout(3_000);
	await stop(page);
	await page.waitForTimeout(2_000);
	expect(otherHosts, 'requests to another host').toEqual([]);
});

// Chrome and Firefox on an iPhone say Safari with no Version part: the library then asks for a page's canvas, and a worker
// has no page (phone-camera-web).
const IPHONE = 'Mozilla/5.0 (iPhone; CPU iPhone OS 26_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko)';
for (const name of ['CriOS/153.0.0.0', 'FxiOS/155.0'])
	test.describe(name, () => {
		test.use({ userAgent: `${IPHONE} ${name} Mobile/15E148 Safari/604.1` });
		test(`NFR-35 worker: the tracker opens under the browser name ${name} of an iPhone`, async ({ page }) => {
			await openProbe(page);
			await start(page);
			await expect.poll(() => page.evaluate(() => (window as unknown as { __eyesProbe: Probe }).__eyesProbe.frames.length)).toBeGreaterThan(0);
			await stop(page);
		});
	});

test('NFR-35 worker: a browser with no WebGL in a worker is told as too old, not as a slow load', async () => {
	// Its own Chrome: only launch flags take WebGL away inside a worker.
	const browser = await chromium.launch({ channel: 'chrome', args: [...FILE_CAMERA, '--use-fake-ui-for-media-stream', '--disable-gpu', '--disable-software-rasterizer'] });
	try {
		const page = await (await browser.newContext({ permissions: ['camera'] })).newPage();
		await openProbe(page);
		await expect(start(page)).rejects.toThrow('too-old');
	} finally {
		await browser.close();
	}
});
