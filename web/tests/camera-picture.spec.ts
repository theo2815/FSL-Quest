import { expect, test } from '@playwright/test';
import { blockOtherHosts } from './gallery-checks.ts';

// The live picture on SCR-19 Ready, SCR-20 Signing and SCR-22 Missed, on Chrome's fake camera (project camera; never the
// laptop's webcam, and no frame is kept or put in a report): it plays inside each camera frame and is mirrored once
// (live-picture, FR-50). The fixture page lives in the gallery build, served at 4174.
const GALLERY = 'http://localhost:4174';

test('FR-50 live-picture: Ready, Signing and Missed play the live camera picture inside the camera frame, mirrored once', async ({
	page,
	context
}) => {
	const otherHosts = await blockOtherHosts(context, GALLERY);
	await page.goto(`${GALLERY}/gallery/fixture/LivePicture`);
	// Ready and Missed both draw the frame in its ready state; Signing in its signing state.
	await expect(page.locator('[data-camera="ready"] [data-camera-picture] video')).toHaveCount(2);
	await expect(page.locator('[data-camera="signing"] [data-camera-picture] video')).toHaveCount(1);
	// Chrome pauses a muted video that is off screen, and the three screens stand one under the other: each is seen first.
	for (const video of await page.locator('[data-camera-picture] video').all()) {
		await video.scrollIntoViewIfNeeded();
		await expect.poll(() => video.evaluate((v: HTMLVideoElement) => !v.paused && v.readyState >= 2 && v.currentTime > 0)).toBe(true);
	}
	const mirrored = await page.evaluate(() =>
		[...document.querySelectorAll('[data-camera] video')].map((video) => {
			let count = 0;
			for (let el: Element | null = video; el; el = el.parentElement) {
				if (getComputedStyle(el).transform === 'matrix(-1, 0, 0, 1, 0, 0)') count++;
				if (el.matches('[data-camera]')) break;
			}
			return count;
		})
	);
	expect(mirrored).toEqual([1, 1, 1]);
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});
