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

async function expectPlaceholder(page: Page) {
	await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
	await expect(page.getByText(ID, { exact: true })).toBeVisible();
}

test('address: the built site holds a 200.html fallback page', () => {
	expect(existsSync(new URL('../build/200.html', import.meta.url))).toBe(true);
});

test('address: an ID address opens after a reload', async ({ page }) => {
	await page.goto(`/lesson/${ID}`);
	await expectPlaceholder(page);
	await page.reload();
	await expectPlaceholder(page);
});

test('address: a cold ID address opens with the network off', async ({ page, context }) => {
	await page.goto('/');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await page.goto(`/lesson/${ID}`);
	await expectPlaceholder(page);
});

test('address: a visit to an ID address makes no request to another host', async ({ page }) => {
	await page.goto(`/lesson/${ID}`);
	await expectPlaceholder(page);
	await page.waitForLoadState('networkidle');
	// afterEach fails the test on any request to another host.
});
