// The device's rows cannot be read (NFR-33, NFR-40): every address that shows progress says so, with a new try and a way
// home. It never shows "nothing yet" for rows that are there, and never starts a lesson again over its saved run.
import type { Page } from '@playwright/test';
// Relative path: Node refuses a package.json import target outside web/ (as lesson-play.ts reads the text).
import account from '../../shared/text/account.json' with { type: 'json' };
import onboarding from '../../shared/text/onboarding.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { button } from './lesson-play.ts';

const L1 = 'lesson-alphabet-1';
const best = (id: string) => ({ id, quiz: 5, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' });
const card = (page: Page) => page.locator('[data-status=store-failed]');

/** Every page from now on opens the database but cannot read its rows, the settings apart (or only them), until canRead. */
const cannotRead = (page: Page, settings = false) =>
	page.addInitScript((settings) => {
		const w = window as { unreadable?: boolean };
		w.unreadable = true;
		for (const name of ['get', 'getAll', 'openCursor'] as const) {
			const real = Reflect.get(IDBObjectStore.prototype, name) as (...a: unknown[]) => IDBRequest;
			IDBObjectStore.prototype[name] = function (this: IDBObjectStore, ...a: unknown[]) {
				if (w.unreadable && (this.name === 'settings') === settings) throw new DOMException('Connection lost', 'UnknownError');
				return real.apply(this, a);
			} as never;
		}
	}, settings);
const canRead = (page: Page) => page.evaluate(() => void ((window as { unreadable?: boolean }).unreadable = false));

/** The rows of the best and run stores. */
const rows = (page: Page) =>
	page.evaluate(
		() =>
			new Promise<unknown[]>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const tx = open.result.transaction(['best', 'run']);
					const all = [tx.objectStore('best').getAll(), tx.objectStore('run').getAll()];
					tx.oncomplete = () => (open.result.close(), done(all.map((r) => r.result as unknown)));
				};
			})
	);

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL, page }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
	await seed(page, { settings: { lang: 'en', firstOpenDone: true }, best: [best(L1), best('final-alphabet')] });
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

for (const path of [
	'/home',
	'/course/alphabet',
	'/practice',
	'/progress',
	'/certificate?card=alphabet',
	`/lesson/${L1}`,
	`/lesson/${L1}/sign-check`,
	`/practice/lesson/${L1}`,
	'/practice/shuffle',
	'/challenge/challenge-alphabet-1',
	'/final-quest/final-alphabet'
])
	test(`store-failed: NFR-33 ${path} says the rows could not be read and opens once they can`, async ({ page }) => {
		await cannotRead(page);
		await page.goto(path);
		await expect(card(page)).toHaveText(account['err.generic'].en);
		await expect(button(page, 'btn.tohome')).toHaveCount(path === '/home' ? 0 : 1);
		await button(page, 'btn.tryagain').click();
		await expect(card(page)).toBeVisible();
		await expect(page).toHaveURL(path);
		await canRead(page);
		await button(page, 'btn.tryagain').click();
		await expect(card(page)).toHaveCount(0);
		await expect(page.getByRole('button').first()).toBeVisible();
		await expect(page).toHaveURL(path);
		expect(await rows(page)).toMatchObject([[{ stars: 2 }, { stars: 2 }], []]);
	});

test('store-failed: NFR-40 a lesson under way is still at its step once its run can be read, and Home is one tap away', async ({ page }) => {
	await page.goto(`/lesson/${L1}`);
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(button(page, 'btn.back')).toBeVisible();
	const [, before] = await rows(page);
	await cannotRead(page);
	await page.reload();
	await expect(card(page)).toBeVisible();
	await button(page, 'btn.tohome').click();
	await expect(page).toHaveURL('/home');
	await expect(card(page)).toBeVisible();
	await page.goBack();
	await expect(card(page)).toBeVisible();
	await canRead(page);
	expect((await rows(page))[1]).toEqual(before);
	await button(page, 'btn.tryagain').click();
	await expect(button(page, 'btn.next')).toBeVisible();
	expect((await rows(page))[1]).toEqual(before);
});

/** The one settings row. */
const settingsRow = (page: Page) =>
	page.evaluate(
		() =>
			new Promise<unknown>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const row = open.result.transaction('settings').objectStore('settings').get('app');
					row.onsuccess = () => (open.result.close(), done(row.result as unknown));
				};
			})
	);

for (const path of ['/', '/home', `/lesson/${L1}`])
	test(`store-failed: NFR-33 NFR-40 ${path} with settings that cannot be read is never a first open, and what follows is saved`, async ({ page }) => {
		await seed(page, { settings: { lang: 'fil', firstOpenDone: true } });
		await page.waitForURL('/home');
		const before = await settingsRow(page);
		await cannotRead(page, true);
		await page.goto(path);
		await expect(card(page)).toHaveText(account['err.generic'].en);
		await expect(button(page, 'btn.tohome'), 'Home cannot open either').toHaveCount(0);
		await button(page, 'btn.tryagain').click();
		await expect(card(page)).toBeVisible();
		await expect(page).toHaveURL(path);
		await canRead(page);
		await button(page, 'btn.tryagain').click();
		await expect(card(page)).toHaveCount(0);
		await expect(page).toHaveURL(path === '/' ? '/home' : path);
		await expect(page.locator('html')).toHaveAttribute('lang', 'fil');
		expect(await settingsRow(page)).toEqual(before);
		// The page still writes to the device, not to memory only.
		if (!path.startsWith('/lesson')) return;
		await button(page, 'btn.start', 'fil').click();
		await button(page, 'btn.next', 'fil').click();
		await expect.poll(async () => (await rows(page))[1]).toMatchObject([{ planId: L1 }]);
	});

test('store-failed: NFR-33 a browser with no database still goes through the first open, in memory', async ({ page }) => {
	await page.addInitScript(() => Object.defineProperty(window, 'indexedDB', { value: undefined }));
	await page.goto('/');
	await expect(page).toHaveURL('/language');
	await page.getByRole('button', { name: /^English/ }).click();
	await page.getByRole('button', { name: onboarding['s02.guest'].en }).click();
	await expect(page).toHaveURL('/home');
	await expect(card(page)).toHaveCount(0);
});
