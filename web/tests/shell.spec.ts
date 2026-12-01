import { expect, test } from '@playwright/test';

// other hosts: every request of every test must go to the app's own host (NFR-20).
// A request anywhere else is stopped here, before it leaves the laptop, and fails the test.
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = [];
	const own = new URL(baseURL!).host;
	await context.route('**/*', (route) => {
		const url = new URL(route.request().url());
		if (url.host === own) return route.continue();
		otherHosts.push(url.href);
		return route.abort('blockedbyclient');
	});
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

test('offline open: the built site opens with the network off', async ({ page, context }) => {
	await page.goto('/');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await page.reload();
	await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
});

for (const lang of ['en', 'fil', 'ceb']) {
	test(`start page in ${lang}: the name, one line and the html lang`, async ({ page }) => {
		await page.goto(`/?lang=${lang}`);
		await expect(page.locator('html')).toHaveAttribute('lang', lang);
		await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
		await expect(page.locator('main svg')).toBeVisible();
		for (const width of [320, 1366]) {
			await page.setViewportSize({ width, height: 800 });
			await page.screenshot({ path: `../review/UB-03/web/start-${lang}-${width}.png`, fullPage: true });
		}
	});
}
