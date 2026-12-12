// The live feed on the signing screen, on the stand-in's scripted feed (LH-4; F-471, F-472; FR-51).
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
	expect(await frame!.evaluate((el) => el.isConnected), 'the camera frame stayed mounted').toBe(true);

	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
});
