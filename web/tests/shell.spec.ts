import { expect, test } from '@playwright/test';
import common from '../../shared/text/common.json' with { type: 'json' };
import onboarding from '../../shared/text/onboarding.json' with { type: 'json' };
import { seed } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// other hosts: every request of every test must go to the app's own host (NFR-20).
// A request anywhere else is stopped here, before it leaves the laptop, and fails the test.
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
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

for (const lang of ['en', 'fil', 'ceb'] as const) {
	// A first open: / goes on to the language choice (S2-19), in the stored language.
	test(`start page in ${lang}: the first open shows the language choice, the name and the html lang`, async ({ page }) => {
		await seed(page, { settings: { lang } }); // the stored language (Settings, FR-15)
		await expect(page).toHaveURL(/\/language$/);
		await expect(page.locator('html')).toHaveAttribute('lang', lang);
		await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
		await expect(page.getByRole('heading', { name: onboarding['s01.title'][lang] })).toBeVisible();
		for (const width of [320, 1366]) {
			await page.setViewportSize({ width, height: 800 });
			await page.screenshot({ path: `../review/UB-03/web/start-${lang}-${width}.png`, fullPage: true });
		}
	});
}

// S2-16: the tests run on a dev build (FSLQ_BUILD unset), which says what it is (F-036) and is not listed (F-057).
test('FR-21 build: a dev build shows the preview line in English, Filipino and Cebuano', async ({ page }) => {
	for (const lang of ['en', 'fil', 'ceb'] as const) {
		await seed(page, { settings: { lang } });
		await expect(page.getByText(common['build.preview'][lang], { exact: true })).toBeVisible();
	}
});

test('FR-21 build: a dev build asks search engines not to list it (meta robots noindex)', async ({ page }) => {
	await page.goto('/');
	await expect(page.locator('meta[name="robots"]')).toHaveAttribute('content', 'noindex');
	// In the built page itself, before any script runs: a search engine may not run it.
	const html = await (await page.request.get('/')).text();
	expect(html).toContain('<meta name="robots" content="noindex"');
});
