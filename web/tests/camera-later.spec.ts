// Sign Check later in the camera stand-in build (S3-14a; FR-134, FR-32): the camera-only run of a lesson at its address.
import type { Page } from '@playwright/test';
// Relative path: Node refuses a package.json import target outside web/ (as lesson-play.ts reads the text).
import home from '../../shared/text/home.json' with { type: 'json' };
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

// S3-14b (FR-134, F-198): the two ways in, the quest map and Practice.
const quizOnly = { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, passedAt: '2026-12-06T09:00:00.000Z' };

test('camera-later: FR-134 the quest map offers Do Sign Check on a lesson with a passed quiz and the Practice screen lists it too', async ({ page }) => {
	await seed(page, { best: { ...quizOnly, signCheckPassed: false } });
	await page.goto('/course/alphabet');
	await expect(page.getByText(home['s10.later'].en, { exact: true })).toBeVisible();
	await page.locator('li', { hasText: home['s10.later.text'].en }).getByRole('button').click();
	await expect(page).toHaveURL(/\/lesson\/lesson-alphabet-1\/sign-check$/);
	await page.goto('/practice');
	await expect(page.getByText(say('s36.later'), { exact: true })).toBeVisible();
});

test('camera-later: the offer is gone after a camera pass', async ({ page }) => {
	await seed(page, { best: { ...quizOnly, signCheckPassed: true } });
	await page.goto('/course/alphabet');
	await expect(page.locator('.mark[data-status]').nth(0)).toContainText(say('mark.mastered'));
	await expect(page.getByText(home['s10.later'].en, { exact: true })).toHaveCount(0);
});
