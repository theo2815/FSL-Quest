// Lesson camera flow in the camera stand-in build (S3-12a; FR-26, FR-45, FR-46).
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

test('camera-lesson: FR-26 the quiz result leads to the camera permission and then the Ready screen', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await expect(page.getByText(say('s19.word', 'en', { sign: 'Letter A' }))).toBeVisible();
});

test('camera-lesson: FR-45 Skip for now on the Ready screen shows the skipped screen and then the summary', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await expect(page.getByText(say('s19.word', 'en', { sign: 'Letter A' }))).toBeVisible();
	await button(page, 'btn.skip').click();
	await expect(page.getByText(say('s23.title'))).toBeVisible();
	await button(page, 'btn.continue').click();
	await expect(page.getByText(say('s24.ins'))).toBeVisible();
});
