import { expect, test } from '@playwright/test';
import { blockOtherHosts } from './gallery-checks.ts';

// The live picture on SCR-20 Signing, on Chrome's fake camera (project camera; never the laptop's webcam, and no frame
// is kept or put in a report): it plays inside the camera frame and is mirrored once (live-picture, FR-50). The
// fixture page lives in the gallery build, served at 4174.
const GALLERY = 'http://localhost:4174';

test('FR-50 live-picture: the Signing screen plays the live camera picture inside the camera frame, mirrored once', async ({
	page,
	context
}) => {
	const otherHosts = await blockOtherHosts(context, GALLERY);
	await page.goto(`${GALLERY}/gallery/fixture/LivePicture`);
	await expect(page.locator('[data-camera="signing"] [data-camera-picture] video')).toHaveCount(1);
	await page.waitForFunction(() => {
		const v = document.querySelector<HTMLVideoElement>('[data-camera-picture] video');
		return v !== null && !v.paused && v.readyState >= 2 && v.currentTime > 0;
	});
	const mirrored = await page.evaluate(() => {
		let count = 0;
		for (let el: Element | null = document.querySelector('[data-camera] video'); el; el = el.parentElement) {
			if (getComputedStyle(el).transform === 'matrix(-1, 0, 0, 1, 0, 0)') count++;
			if (el.matches('[data-camera]')) break;
		}
		return count;
	});
	expect(mirrored).toBe(1);
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});
