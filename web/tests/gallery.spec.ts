import { expect, test } from '@playwright/test';
import { blockOtherHosts, CHECKS, FIXTURES, galleryEntries, LANGS, runChecks } from './gallery-checks.ts';

// Runs against the gallery build (playwright.config.ts, project gallery). Every test fails if a request left the app.
let otherHosts: string[] = [];
test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});
test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

const entries = galleryEntries();

test('the gallery index lists every entry', async ({ page }) => {
	await page.goto('/gallery');
	// The gallery is loaded after the page itself (a dynamic import): wait for its index, as runChecks waits for an entry.
	await page.locator('main.index').waitFor();
	const listed = await page.locator('[data-entry-link]').evaluateAll((links) => links.map((a) => a.getAttribute('data-entry-link')));
	expect(listed.sort()).toEqual(entries.map((e) => e.path).sort());
});

// Every check on every entry, in each language (the languages check). Each problem is also kept as an annotation
// named after its check, so tools/verify.py can print one line per check.
for (const entry of entries) {
	for (const lang of LANGS) {
		test(`${entry.path} (${lang})`, async ({ page }) => {
			const found = await runChecks(page, entry, lang);
			const problems = CHECKS.flatMap((check) => found[check].map((p) => `${check}: ${p}`));
			for (const check of CHECKS) for (const p of found[check]) test.info().annotations.push({ type: check, description: p });
			expect(problems).toEqual([]);
		});
	}
}

// The self-test: each check must pass on the good fixture and find its planted mistake on the bad one.
test('self-test: every check passes on the good fixture', async ({ page }) => {
	const found = await runChecks(page, FIXTURES.good, 'en');
	for (const check of CHECKS) expect.soft(found[check], `${check} on the good fixture`).toEqual([]);
});

test('self-test: every check fails on the bad fixture', async ({ page }) => {
	const found = await runChecks(page, FIXTURES.bad, 'en');
	for (const check of CHECKS) {
		for (const p of found[check]) test.info().annotations.push({ type: `found ${check}`, description: p });
		expect.soft(found[check].length, `${check} must find its planted mistake on the bad fixture`).toBeGreaterThan(0);
	}
});
