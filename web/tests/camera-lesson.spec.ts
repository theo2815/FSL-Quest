// Lesson camera flow in the camera stand-in build (S3-12a; FR-26, FR-45, FR-46).
import type { Page } from '@playwright/test';
import { expect, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { button, playToCamera, say } from './lesson-play.ts';

let otherHosts: string[] = [];

/** The lesson's row of the best store in IndexedDB. */
const bestRow = (page: Page, id: string) =>
	page.evaluate(
		(id) =>
			new Promise<Record<string, unknown> | undefined>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const get = open.result.transaction('best').objectStore('best').get(id);
					get.onsuccess = () => (open.result.close(), done(get.result as Record<string, unknown> | undefined));
				};
			}),
		id
	);

/** The marks of the stops on the Alphabet quest map, in path order. */
const stops = (page: Page) => page.locator('.mark[data-status]');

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

test('camera-lesson: FR-32 Skip for now completes the lesson and Lesson 2 opens', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.skip').click();
	await expect(page.getByText(say('s23.title'))).toBeVisible();
	await button(page, 'btn.continue').click();
	await expect(page.getByText(say('s24.ins'))).toBeVisible();
	await button(page, 'btn.continue').click();
	expect(await bestRow(page, 'lesson-alphabet-1')).toMatchObject({ completed: true, quizPassed: true, signCheckPassed: false });
	await page.goto('/course/alphabet');
	await expect(stops(page).nth(0)).toContainText(say('mark.completed'));
	await expect(stops(page).nth(1)).toContainText(say('mark.notstarted'));
});

test('camera-lesson: FR-32 a camera pass makes the lesson Mastered', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(page.getByText(say('s24.ins'))).toBeVisible();
	expect(await bestRow(page, 'lesson-alphabet-1')).toMatchObject({ signCheckPassed: true });
	await page.goto('/course/alphabet');
	await expect(stops(page).nth(0)).toContainText(say('mark.mastered'));
});

test('camera-lesson: FR-54 the passed screen shows Camera on while the camera runs, and not once it stops', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await expect(page.getByText(say('s21.word'))).toBeVisible();
	const mark = page.locator('[data-status="camera-on"]');
	await expect(mark).toHaveText(say('cam.on'));
	await page.evaluate(() => dispatchEvent(new Event('pagehide')));
	await expect(mark).toHaveCount(0);
	await expect(page.getByText(say('s21.word'))).toBeVisible();
});

test('camera-lesson: FR-54 while the checker loads the top bar and the camera frame say the same', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }], { loadMs: 4000 });
	await playToCamera(page);
	await button(page, 's16.on').click();
	// The stand-in opens no camera: both marks say off until it is ready.
	await expect(page.locator('[data-camera="getting-ready"] [data-status="camera-off"]')).toHaveText(say('cam.off'));
	await expect(page.locator('[data-status="camera-off"]')).toHaveCount(2);
	await expect(page.locator('[data-status="camera-on"]')).toHaveCount(0);
	await expect(page.locator('[data-camera="ready"] [data-status="camera-on"]')).toHaveText(say('cam.on'));
	await expect(page.locator('[data-status="camera-off"]')).toHaveCount(0);
});

test('camera-lesson: live-picture FR-50 the Ready and Missed screens draw the camera picture; the stand-in has no stream, so it is a plain box', async ({ page }) => {
	await setStandIn(page, [{ kind: 'not-matched', hint: 'light' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	const picture = page.locator('[data-camera] [data-camera-picture]');
	await expect(picture).toHaveCount(1);
	await expect(picture.locator('video')).toHaveCount(0);
	await button(page, 'btn.start').click();
	await expect(page.getByText(say('s22.miss', 'en', { sign: 'Letter A' }))).toBeVisible();
	await expect(picture).toHaveCount(1);
	await expect(picture.locator('video')).toHaveCount(0);
});
