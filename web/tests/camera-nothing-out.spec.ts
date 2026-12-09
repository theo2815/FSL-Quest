// A camera step sends nothing out (S3-12c; FR-42, NFR-20, SR-12; F-278, F-261), in the camera stand-in build of
// S3-09c. No request goes to another host (blockOtherHosts), and none to our own host sends anything (watchOwnBodies).
// What this spec cannot see:
// - the stand-in sends nothing by itself, so this spec proves that the flow around the camera step sends nothing;
// - the real tracker's sender is blocked by the page's content security policy, proved by S3-01 and S3-07a;
// - the frames of the real camera never reach a request, because `signcheck` has no network code (S3-07b).
import { expect, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts, watchOwnBodies } from './gallery-checks.ts';
import { button, playToCamera, say } from './lesson-play.ts';

let otherHosts: string[] = [];
let own: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
	own = await watchOwnBodies(context, baseURL!);
});

test.afterEach(async ({ page }) => {
	await page.close(); // a send made on leaving the page (pagehide, a beacon) is listed before the lists are read
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
	expect(own, 'own host: requests that sent something').toEqual([]);
});

test('camera-nothing-out: FR-42 a lesson with a camera step and a matched try sends only GETs to our own address', async ({ page, baseURL }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await expect(page.getByText(say('s21.ins'))).toBeVisible();
	await button(page, 'btn.next').click();
	await expect(page.getByText(say('s24.ins'))).toBeVisible();
	const loaded = await page.evaluate(() => performance.getEntriesByType('resource').map((e) => e.name));
	const origin = new URL(baseURL!).origin;
	expect(loaded.filter((name) => new URL(name).origin !== origin),'resources from another origin').toEqual([]);
});

test('camera-nothing-out: FR-42 Skip for now sends nothing out either', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 'btn.skip').click();
	await expect(page.getByText(say('s23.title'))).toBeVisible();
});

test('camera-nothing-out: FR-42 a refused camera sends nothing out', async ({ page }) => {
	await setStandIn(page, [], { failStart: 'refused' });
	await playToCamera(page);
	await button(page, 's16.on').click();
	await expect(page.getByText(say('s17a.ins'))).toBeVisible();
	await button(page, 'btn.skip').click();
	await expect(page.getByText(say('s23.title'))).toBeVisible();
});
