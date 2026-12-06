import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import lesson1 from '../../shared/content/lessons/lesson-alphabet-1.json' with { type: 'json' };
import common from '../../shared/text/common.json' with { type: 'json' };
import home from '../../shared/text/home.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// Home and the quest map in the built app, as a guest (S2-21; F-010, F-067, F-186; FR-22 to FR-25, FR-125).
const TEXT = { ...common, ...home } as Record<string, { en: string }>;
const say = (key: string, slots: Record<string, string> = {}) => TEXT[key].en.replace(/\{(\w+)\}/g, (_, k: string) => slots[k]);
const COURSES = ['course.alphabet', 'course.everyday', 'course.school', 'course.health'].map((k) => say(k));
// An island's name starts with its own name, after "Next" on the next one; a locked one's name also says what opens it.
// The course and lesson names hold no regular-expression signs.
const island = (page: Page, name: string) => page.getByRole('button', { name: new RegExp(`^(${say('mark.next')} )?${name} `) });
const tab = (page: Page, key: string) => page.getByRole('navigation').getByRole('button', { name: say(key), exact: true });

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL, page }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
	await seed(page, { settings: { lang: 'en', firstOpenDone: true } });
	await page.goto('/home');
	await page.getByRole('button', { name: say('btn.start'), exact: true }).waitFor();
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

test('home: FR-22 a fresh guest sees four cards, three locked, and Lesson 1 as the next step', async ({ page }) => {
	for (const name of COURSES) await expect(island(page, name)).toBeVisible();
	for (const name of COURSES.slice(1)) await expect(island(page, name)).toHaveAttribute('aria-disabled', 'true');
	await expect(island(page, COURSES[0])).not.toHaveAttribute('aria-disabled', 'true');
	await expect(page.getByText(lesson1.name.en, { exact: true })).toBeVisible();
});

test('home: opening Alphabet shows its quest map with the locks', async ({ page }) => {
	await island(page, COURSES[0]).click();
	await expect(page).toHaveURL(/\/course\/alphabet$/);
	await expect(island(page, lesson1.name.en)).not.toHaveAttribute('aria-disabled', 'true');
	// Every stop after Lesson 1 is locked, and the one after it says Lesson 1 opens it.
	await expect(page.locator('button[aria-disabled="true"]')).toHaveCount(8);
	await expect(page.getByText(say('s10.opens.after', { name: lesson1.name.en }), { exact: true })).toBeVisible();
});

test('home: the four tabs do not pile up history (history.length is the same after four taps)', async ({ page }) => {
	const before = await page.evaluate(() => history.length);
	for (const [key, url] of [
		['nav.settings', /\/settings$/],
		['nav.home', /\/home$/],
		['nav.settings', /\/settings$/],
		['nav.home', /\/home$/]
	] as const) {
		await tab(page, key).click();
		await expect(page).toHaveURL(url);
	}
	expect(await page.evaluate(() => history.length)).toBe(before);
});

test('home: Back from the quest map returns to Home', async ({ page }) => {
	await island(page, COURSES[0]).click();
	await expect(page).toHaveURL(/\/course\/alphabet$/);
	await page.goBack();
	await expect(page).toHaveURL(/\/home$/);
	await expect(island(page, COURSES[0])).toBeVisible();
});

test('home: the offline chip shows with the network off', async ({ page, context }) => {
	await expect(page.getByText(say('chip.offline'), { exact: true })).toHaveCount(0);
	await context.setOffline(true);
	await expect(page.getByText(say('chip.offline'), { exact: true })).toBeVisible();
});
