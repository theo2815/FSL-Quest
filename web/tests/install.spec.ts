import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import lesson2 from '../../shared/content/lessons/lesson-alphabet-2.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { best, button, firstRun, offlineReady, say } from './offline-fixture.ts';

// Install and offline on the website (S2-29b; F-035, F-050; FR-121, FR-125, FR-127): the manifest and its icons, the
// browser warning once, the install sheet following the worker, Needs internet on the map, the offline chip.
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** A message as our worker sends it. S2 has no media to download (the worker reports 0 of 0 at once), so the test plays
 *  the worker's progress, from the worker that controls the page; the page refuses any other source. */
const fromWorker = (page: Page, done: number, total: number) =>
	page.evaluate(
		(p) => navigator.serviceWorker.dispatchEvent(new MessageEvent('message', { data: { type: 'offline-progress', stopped: false, ...p }, source: navigator.serviceWorker.controller })),
		{ done, total }
	);
/** Call before the page opens; waitAnswer then waits until the worker reports every file saved. Unlike offlineReady
 *  it asks nothing: the page's own question is the only one, so once its answer is in, no late real answer can
 *  overwrite a fromWorker message (each question gets an answer, and every listener hears every answer).
 *  shortcut: holds while the worker has no media to report (it then never broadcasts); revisit when media lands. */
const listenForAnswer = (page: Page) =>
	page.addInitScript(() =>
		navigator.serviceWorker.addEventListener('message', (e: MessageEvent<{ type?: string; done?: number; total?: number; stopped?: boolean }>) => {
			if (e.data.type === 'offline-progress' && e.data.done === e.data.total && !e.data.stopped) Object.assign(window, { answered: true });
		})
	);
const waitAnswer = (page: Page) => page.waitForFunction(() => 'answered' in window);
const sheet = (page: Page, title: string) => page.getByRole('dialog', { name: title });
/** browserWarned of the settings row, read straight from the app's IndexedDB. */
const storedWarned = (page: Page) =>
	page.evaluate(
		() =>
			new Promise<unknown>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const get = open.result.transaction('settings').objectStore('settings').get('app');
					get.onsuccess = () => (open.result.close(), done((get.result as { browserWarned?: unknown } | undefined)?.browserWarned));
				};
			})
	);

test('install: the manifest is linked and its icons load', async ({ page, request }) => {
	await page.goto('/');
	const href = await page.locator('link[rel=manifest]').getAttribute('href');
	const manifest = (await (await request.get(new URL(href!, page.url()).href)).json()) as { icons: { src: string }[] };
	const links = await page.locator('link[rel=icon], link[rel=apple-touch-icon]').evaluateAll((els) => els.map((e) => (e as HTMLLinkElement).href));
	expect(links).toHaveLength(2);
	for (const src of [...manifest.icons.map((i) => new URL(i.src, page.url()).href), ...links]) {
		const res = await request.get(src);
		expect(res.status(), src).toBe(200);
		expect(res.headers()['content-type'], src).toBe('image/png');
	}
});

test('install: FR-127 a plain tab shows the browser warning once, and no sign-up button', async ({ page }) => {
	await firstRun(page);
	await seed(page, { best: best('lesson-alphabet-1'), settings: { browserWarned: false } });
	await page.goto('/home');
	const warning = sheet(page, say('s08.title'));
	await expect(warning).toBeVisible();
	await expect(warning.getByRole('button', { name: say('btn.signup') })).toHaveCount(0);
	await warning.getByRole('button', { name: say('btn.ok'), exact: true }).click();
	await expect(warning).toHaveCount(0);
	// The fact is written after the tap: wait until it is stored, then open the site again.
	await expect.poll(() => storedWarned(page)).toBe(true);
	await page.reload();
	await expect(page.getByRole('navigation')).toBeVisible();
	await expect(warning).toHaveCount(0);
});

test('install: FR-121 the sheet shows downloading, then ready, as the worker reports', async ({ page }) => {
	await listenForAnswer(page);
	await firstRun(page);
	await waitAnswer(page);
	await expect(sheet(page, say('s42.title'))).toHaveCount(0); // every file saved and no install offer: nothing to say
	await fromWorker(page, 1, 3);
	const downloading = sheet(page, say('s42.title'));
	await expect(downloading.getByText(say('s42.loading', { done: 1, total: 3 }))).toBeVisible();
	// The browser made no install offer, so no Add to home screen.
	await expect(downloading.getByRole('button', { name: say('s42.add') })).toHaveCount(0);
	await fromWorker(page, 3, 3);
	const ready = sheet(page, say('s42b.title'));
	await expect(ready).toBeVisible();
	await ready.getByRole('button', { name: say('btn.continue'), exact: true }).click();
	await expect(ready).toHaveCount(0);
});

test('install: FR-125 Needs internet shows for a stop not yet saved, offline', async ({ page, context }) => {
	await firstRun(page);
	await offlineReady(page); // before seed's page loads (offlineReady says why)
	await seed(page, { best: best('lesson-alphabet-1') });
	await listenForAnswer(page);
	await page.goto('/course/alphabet');
	await waitAnswer(page);
	await context.setOffline(true);
	await fromWorker(page, 1, 3); // the download is not finished
	const stop = page.getByRole('button', { name: new RegExp(`^(${say('mark.next')} )?${lesson2.name.en} `) });
	await expect(stop).toContainText(say('s10.need'));
	await stop.click();
	const needs = sheet(page, say('s40.title.lesson'));
	await expect(needs).toBeVisible();
	await expect(page).toHaveURL(/\/course\/alphabet$/);
	await button(page, 'btn.ok').click();
	await expect(needs).toHaveCount(0);
});

test('install: FR-125 the offline chip shows on Home, Practice, Progress and Settings with the network off', async ({ page, context }) => {
	await firstRun(page);
	await offlineReady(page);
	await context.setOffline(true);
	for (const path of ['/home', '/practice', '/progress', '/settings']) {
		await page.goto(path);
		await expect(page.getByText(say('chip.offline')).first(), path).toBeVisible();
	}
});
