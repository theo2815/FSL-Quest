// The live feed on the signing screen, on the stand-in's scripted feed (LH-4; F-471, F-472; FR-51).
import type { Page } from '@playwright/test';
import { expect, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { button, playToCamera, say } from './lesson-play.ts';

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

test("camera-live: F-471 after a can't-see answer the next try says No try used until the hand is seen, in the same frame", async ({ page }) => {
	await setStandIn(page, [
		{ kind: 'cant-see', reason: 'no-hand', live: [{ show: 'gone', ms: 1000 }] },
		{ kind: 'matched', live: [{ show: 'gone', ms: 2500 }, { show: 'away', ms: 2500 }, { show: 'match', ms: 1500 }] }
	]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();

	const cam = page.locator('[data-camera]');
	const strip = cam.locator('[data-strip]');
	const tag = cam.locator('.tag', { hasText: say('cam.notry') });
	await expect(cam).toHaveAttribute('data-camera', 'no-hands');
	await expect(strip).toHaveText(say('s20b.alert.nohand'));
	await expect(tag).toBeVisible();
	const frame = await cam.elementHandle();

	// The hand is back: the strip asks for the sign again and the tag shows the try, in the frame that was already there.
	await expect(cam).toHaveAttribute('data-camera', 'signing', { timeout: 10_000 });
	await expect(strip).toHaveText(say('s20.now', 'en', { sign: 'Letter A' }));
	await expect(cam.locator('.tag', { hasText: say('cam.try1', 'en', { n: 1, total: 3 }) })).toBeVisible();
	await expect(tag).toHaveCount(0);
	expect(await frame.evaluate((el) => el.isConnected), 'the camera frame stayed mounted').toBe(true);

	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
});

// Counts the skeleton's white and green pixels. Test code only: the app never reads its canvas back (FR-42).
const inks = (page: Page) =>
	page.locator('[data-camera] canvas.live-skeleton').evaluate((c: HTMLCanvasElement) => {
		const px = c.getContext('2d')!.getImageData(0, 0, c.width, c.height).data;
		let [white, green] = [0, 0];
		for (let i = 0; i < px.length; i += 4) {
			const [r, g, b, a] = [px[i], px[i + 1], px[i + 2], px[i + 3]];
			if (a < 250) continue;
			if (r > 240 && g > 240 && b > 240) white++;
			else if (Math.abs(r - 0x5f) < 12 && Math.abs(g - 0xbf) < 12 && Math.abs(b - 0x7a) < 12) green++;
		}
		return { white, green };
	});

test('camera-live: F-469 F-485 the skeleton sits in the picture layer of Ready and Signing, mirrored once, white until the hand matches', async ({
	page
}) => {
	await setStandIn(page, [{ kind: 'matched', live: [{ show: 'away', ms: 2500 }, { show: 'match', ms: 2500 }] }]);
	await playToCamera(page);
	await button(page, 's16.on').click();

	// Ready: one canvas inside the frame's picture layer, mirrored once by that layer, beside the picture and no second video.
	const skeleton = page.locator('[data-camera] [data-camera-picture] canvas.live-skeleton');
	await expect(skeleton).toHaveCount(1);
	await expect(page.locator('[data-camera] canvas')).toHaveCount(1);
	expect(await page.locator('[data-camera] video').count()).toBeLessThanOrEqual(1);
	const mirrors = () =>
		page.evaluate(() =>
			[...document.querySelectorAll('[data-camera] video, [data-camera] canvas')].map((el) => {
				let count = 0;
				for (let at: Element | null = el; at; at = at.parentElement) {
					if (getComputedStyle(at).transform === 'matrix(-1, 0, 0, 1, 0, 0)') count++;
					if (at.matches('[data-camera]')) break;
				}
				return count;
			})
		);
	expect((await mirrors()).every((n) => n === 1)).toBe(true);
	// The stand-in sends frames only during a try, so Ready draws nothing yet (outside a try every frame is white: live.test.ts).
	expect(await inks(page)).toEqual({ white: 0, green: 0 });

	await button(page, 'btn.start').click();
	await expect(page.locator('[data-camera]')).toHaveAttribute('data-camera', 'signing');
	await expect(skeleton).toHaveCount(1);
	expect((await mirrors()).every((n) => n === 1)).toBe(true);
	// Seen but not matching: white, with no glow.
	await expect.poll(async () => (await inks(page)).white).toBeGreaterThan(50);
	expect((await inks(page)).green).toBe(0);
	await expect(skeleton).not.toHaveClass(/matching/);
	// Matching: green, with the glow class.
	await expect(skeleton).toHaveClass(/matching/, { timeout: 10_000 });
	await expect.poll(async () => (await inks(page)).green).toBeGreaterThan(50);
	expect((await inks(page)).white).toBe(0);

	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
});

test('camera-live: F-489 FR-129 the recorder shows no skeleton: its camera frame has no canvas', async ({ page }) => {
	await page.goto('/record');
	await expect(page.locator('main.recorder [data-camera]')).toBeVisible();
	await expect(page.locator('canvas, .live-skeleton')).toHaveCount(0);
});
