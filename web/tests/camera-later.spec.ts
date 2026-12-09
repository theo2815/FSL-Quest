// Sign Check later in the camera stand-in build (S3-14a; FR-134, FR-32): the camera-only run of a lesson at its address.
import type { Page } from '@playwright/test';
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { button, say } from './lesson-play.ts';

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

test.beforeEach(async ({ context, baseURL, page }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
	await seed(page, { settings: { lang: 'en', firstOpenDone: true } });
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

test('camera-later: FR-134 a passed quiz with no Sign Check opens the camera-only run and a pass makes the lesson Mastered', async ({ page }) => {
	const passedAt = '2026-12-06T09:00:00.000Z';
	await seed(page, {
		best: {
			id: 'lesson-alphabet-1',
			quiz: 5,
			stars: 3,
			points: 50,
			completed: true,
			quizPassed: true,
			signCheckPassed: false,
			passedAt
		}
	});
	await setStandIn(page, [{ kind: 'matched' }]);
	await page.goto('/lesson/lesson-alphabet-1/sign-check');
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(page).toHaveURL(/\/course\/alphabet$/);
	expect(await bestRow(page, 'lesson-alphabet-1')).toMatchObject({
		quiz: 5,
		stars: 3,
		quizPassed: true,
		signCheckPassed: true
	});
	await expect(page.locator('.mark[data-status]').nth(0)).toContainText(say('mark.mastered'));
});

test('camera-later: FR-134 the address of a lesson whose quiz is not passed goes home', async ({ page }) => {
	await page.goto('/lesson/lesson-alphabet-2/sign-check');
	await expect(page).toHaveURL(/\/home$/);
	expect(await bestRow(page, 'lesson-alphabet-2')).toBeUndefined();
});
