// The two waits before the first Ready screen (first-download-wait-web; FR-45): the first download of the sign check has
// its own words, and the load limit waits for the browser's camera question. The real checker in the ordinary build at 4173.
import type { Page } from '@playwright/test';
import numbers from '../../shared/rules/numbers.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts, watchOwnBodies } from './gallery-checks.ts';
import { button, say, type Lang } from './lesson-play.ts';

test.use({ baseURL: 'http://localhost:4173' });

const LIMIT_MS = numbers.signCheck.loadLimitSeconds * 1000;
const STEP = '/lesson/lesson-alphabet-1/sign-check';
let otherHosts: string[] = [];
let own: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	test.slow();
	otherHosts = await blockOtherHosts(context, baseURL!);
	own = await watchOwnBodies(context, baseURL!);
});

test.afterEach(async ({ page }) => {
	await page.close();
	expect({ otherHosts, own }, 'nothing left the app').toEqual({ otherHosts: [], own: [] });
});

const start = (page: Page, lang: Lang = 'en') =>
	seed(page, {
		settings: { lang },
		best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' }
	});
const line = (page: Page, key: string, lang: Lang = 'en') => page.getByText(say(key, lang), { exact: true });

for (const lang of ['en', 'fil', 'ceb'] as const)
	test(`camera-first-download: FR-45 the first download says it can take a minute or two (${lang}), and saved files keep the old words`, async ({ page, context }) => {
		let send = () => {};
		const held = new Promise<void>((done) => (send = done));
		await context.route('**/models/hand_landmarker.*', async (route) => {
			await held;
			await route.continue();
		});
		await start(page, lang);
		await page.goto(STEP);
		await button(page, 's16.on', lang).click();
		await expect(line(page, 's18a.first', lang)).toBeVisible({ timeout: 40_000 });
		await expect(line(page, 's18a.ins', lang)).toHaveCount(0);
		await expect(button(page, 'btn.skip', lang)).toBeEnabled();
		send();
		await expect(button(page, 'btn.start', lang)).toBeVisible({ timeout: 40_000 });

		// Every file is on the device now: the next opening shows only the old words, however short it is.
		await expect
			.poll(() => page.evaluate(async () => {
				const urls = (await Promise.all((await caches.keys()).map(async (k) => (await (await caches.open(k)).keys()).map((r) => r.url)))).flat();
				return ['/hand_landmarker.', '/checker.', 'vision_wasm_module_internal.js', 'vision_wasm_module_internal.wasm'].every((f) => urls.some((u) => u.includes(f)));
			}), { timeout: 40_000 })
			.toBe(true);
		await page.goto(STEP);
		await button(page, 's16.on', lang).waitFor();
		await page.evaluate(() => {
			const seen = ((window as unknown as { __seen: string[] }).__seen = []) as string[];
			new MutationObserver(() => seen.push(document.body.innerText)).observe(document.body, { childList: true, subtree: true, characterData: true });
		});
		await button(page, 's16.on', lang).click();
		await expect(button(page, 'btn.start', lang)).toBeVisible({ timeout: 40_000 });
		const seen = (await page.evaluate(() => (window as unknown as { __seen: string[] }).__seen)).join('\n');
		expect(seen).toContain(say('s18a.ins', lang));
		expect(seen).not.toContain(say('s18a.first', lang));
	});

test('camera-first-download: FR-45 while the camera question is open the load limit does not run, and Skip for now works', async ({ page }) => {
	// The browser's question, open until the test answers it; then a made-up plain grey camera.
	await page.addInitScript(() => {
		const status = Object.assign(new EventTarget(), { state: 'prompt' });
		navigator.permissions.query = () => Promise.resolve(status as unknown as PermissionStatus);
		navigator.mediaDevices.getUserMedia = () =>
			new Promise((done) => {
				const w = window as unknown as { __asked?: number };
				w.__asked = (w.__asked ?? 0) + 1;
				(window as unknown as { __allow: () => void }).__allow = () => {
					status.state = 'granted';
					status.dispatchEvent(new Event('change'));
					const ctx = Object.assign(document.createElement('canvas'), { width: 640, height: 480 }).getContext('2d')!;
					setInterval(() => ctx.fillRect(0, 0, 640, 480), 33);
					done(ctx.canvas.captureStream(30));
				};
			});
	});
	const open = async () => {
		await page.goto(STEP);
		await button(page, 's16.on').click();
		await expect(line(page, 's18a.ins')).toBeVisible();
	};
	await start(page);
	await open();
	await page.waitForTimeout(LIMIT_MS + 3000);
	await expect(line(page, 's18a.ins')).toBeVisible();
	await expect(line(page, 's18b.failed.load')).toHaveCount(0);
	await expect(line(page, 's18b.failed.stopped')).toHaveCount(0);
	await page.evaluate(() => (window as unknown as { __allow: () => void }).__allow());
	await expect(button(page, 'btn.start')).toBeVisible({ timeout: 40_000 });

	await open();
	// Each skip goes on to the next letter, which asks for the camera again.
	const asked = () => page.evaluate(() => (window as unknown as { __asked: number }).__asked);
	for (const n of [1, 2]) {
		await expect.poll(asked).toBe(n);
		await button(page, 'btn.skip').click();
	}
	await expect.poll(asked).toBe(3);
});
