// A camera that stops sending pictures says so (camera-steady-web; FR-45, FR-51, FR-54): the real checker in the ordinary
// build at 4173, on a made-up plain grey camera that the test freezes, or with a hand finder that the test silences.
import type { Page } from '@playwright/test';
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts, watchOwnBodies } from './gallery-checks.ts';
import { button, say } from './lesson-play.ts';

test.use({ baseURL: 'http://localhost:4173' });

type Broken = { __frozen: boolean; __deaf: boolean; __tracks: MediaStreamTrack[] };
let otherHosts: string[] = [];
let own: string[] = [];

test.beforeEach(async ({ context, page, baseURL }) => {
	test.slow();
	otherHosts = await blockOtherHosts(context, baseURL!);
	own = await watchOwnBodies(context, baseURL!);
	await page.addInitScript(() => {
		const w = window as unknown as Broken;
		[w.__frozen, w.__deaf, w.__tracks] = [false, false, []];
		navigator.mediaDevices.getUserMedia = () => {
			const ctx = Object.assign(document.createElement('canvas'), { width: 640, height: 480 }).getContext('2d')!;
			// A canvas that is not painted sends no picture, and its track stays on: a frozen camera.
			const paint = () => {
				if (w.__frozen) return;
				ctx.fillStyle = 'rgb(150 150 150)';
				ctx.fillRect(0, 0, 640, 480);
			};
			paint();
			setInterval(paint, 33);
			const stream = ctx.canvas.captureStream(30);
			w.__tracks.push(...stream.getTracks());
			return Promise.resolve(stream);
		};
		// A hand finder that is asked and never answers.
		const post = Object.getOwnPropertyDescriptor(Worker.prototype, 'postMessage')!.value as (this: Worker, message: unknown, transfer: Transferable[]) => void;
		Worker.prototype.postMessage = function (this: Worker, message: unknown, transfer: Transferable[]) {
			if (!(w.__deaf && (message as { type?: string }).type === 'frame')) post.call(this, message, transfer);
		} as typeof Worker.prototype.postMessage;
	});
});

test.afterEach(async ({ page }) => {
	await page.close();
	expect({ otherHosts, own }, 'nothing left the app').toEqual({ otherHosts: [], own: [] });
});

const set = (page: Page, change: Partial<Broken>) => page.evaluate((c) => void Object.assign(window, c), change);
const cameraOff = (page: Page) => page.evaluate(() => (window as unknown as Broken).__tracks.every((t) => t.readyState === 'ended'));

for (const [what, broken] of [['a frozen camera', { __frozen: true }], ['a dead hand finder', { __deaf: true }]] as const) {
	test(`camera-stopped: FR-45 ${what} says the sign check stopped, uses no try, and Try again and Skip for now work`, async ({ page }) => {
		await seed(page, { best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' } });
		await page.goto('/lesson/lesson-alphabet-1/sign-check');
		await button(page, 's16.on').click();
		await expect(button(page, 'btn.start')).toBeVisible({ timeout: 40_000 });
		await set(page, broken);
		await button(page, 'btn.start').click();
		await expect(button(page, 'btn.skip')).toBeEnabled();
		await expect(page.getByText(say('s18b.failed.stopped'), { exact: true })).toBeVisible({ timeout: 25_000 });
		await expect(button(page, 'btn.skip')).toBeEnabled();
		expect(await cameraOff(page)).toBe(true);

		// The camera is back: the same try, 1 of 3. Pictures with no hand keep their own answer.
		await set(page, { __frozen: false, __deaf: false });
		await button(page, 'btn.tryagain').click();
		await expect(button(page, 'btn.start')).toBeVisible({ timeout: 40_000 });
		const cam = page.locator('[data-camera]');
		await expect(cam.locator('.tag', { hasText: say('cam.try1', 'en', { n: 1, total: 3 }) })).toBeVisible();
		await button(page, 'btn.start').click();
		await expect(cam).toHaveAttribute('data-camera', 'no-hands', { timeout: 25_000 });
		await expect(cam.locator('.tag', { hasText: say('cam.notry') })).toBeVisible();
		await button(page, 'btn.skip').click();
		await expect(page.getByText(say('s19.word', 'en', { sign: 'Letter B' }), { exact: true })).toBeVisible();
	});
}
