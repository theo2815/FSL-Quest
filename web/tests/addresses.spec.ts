import { expect, test, type Page } from '@playwright/test';
import { existsSync } from 'node:fs';
import { blockOtherHosts } from './gallery-checks.ts';

// An address that carries an ID has no built page of its own: 200.html opens it, online and offline (S2-09, NFR-35).
const ID = 'lesson-alphabet-1';
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

// The lesson of that ID opens on its intro (S2-10 replaced the placeholder page).
async function expectLesson(page: Page) {
	await expect(page.getByText('Filipino Sign Language (FSL) is the national sign language of Filipino Deaf people (RA 11106).')).toBeVisible();
	await expect(page.getByRole('button', { name: 'Start' })).toBeVisible();
}

test('address: the built site holds a 200.html fallback page', () => {
	expect(existsSync(new URL('../build/200.html', import.meta.url))).toBe(true);
});

test('address: an ID address opens after a reload', async ({ page }) => {
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
	await page.reload();
	await expectLesson(page);
});

test('address: a cold ID address opens with the network off', async ({ page, context }) => {
	await page.goto('/');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
});

test('address: a visit to an ID address makes no request to another host', async ({ page }) => {
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
	await page.waitForLoadState('networkidle');
	// afterEach fails the test on any request to another host.
});
