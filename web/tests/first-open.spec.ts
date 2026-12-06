import type { Page, Request } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import account from '../../shared/text/account.json' with { type: 'json' };
import common from '../../shared/text/common.json' with { type: 'json' };
import onboarding from '../../shared/text/onboarding.json' with { type: 'json' };
import settings from '../../shared/text/settings.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// The first open, the text language and Settings in the built app, as a guest (S2-19; F-010, F-018, F-025; FR-01,
// FR-15 to FR-19, NFR-20). A fresh profile is a test that does not call seed.
type Lang = 'en' | 'fil' | 'ceb';
const TEXT = { ...account, ...common, ...onboarding, ...settings } as Record<string, Record<Lang, string>>;
const say = (key: string, lang: Lang = 'en') => TEXT[key][lang];
const button = (page: Page, key: string, lang: Lang = 'en') => page.getByRole('button', { name: say(key, lang), exact: true });
const best = { id: 'lesson-alphabet-1', quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-05T01:00:00.000Z' };

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** A first open from /: the language choice, then Welcome, then "Start learning" to Home. */
async function firstRun(page: Page, lang: Lang) {
	await page.goto('/');
	await expect(page).toHaveURL(/\/language$/);
	await expect(page.getByRole('heading', { name: say('s01.title', 'en') })).toBeVisible();
	await page.getByRole('button', { name: new RegExp(`^${say(`lang.${lang}`)}`) }).click();
	await expect(page).toHaveURL(/\/welcome$/);
	await expect(page.getByRole('heading', { name: say('s02.title', lang) })).toBeVisible();
	await button(page, 's02.guest', lang).click();
	await expect(page).toHaveURL(/\/home$/);
	await expect(button(page, 'btn.start', lang)).toBeVisible();
}

/** The stored best results, read straight from the app's IndexedDB. */
const storedBest = (page: Page) =>
	page.evaluate(
		() =>
			new Promise<unknown[]>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const all = open.result.transaction('best').objectStore('best').getAll();
					all.onsuccess = () => (open.result.close(), done(all.result as unknown[]));
				};
			})
	);

test('first-open: FR-15 a fresh visit to / shows the language choice, then welcome, then home', async ({ page }) => {
	await firstRun(page, 'fil');
	await expect(page.locator('html')).toHaveAttribute('lang', 'fil');
});

test('first-open: the second visit to / goes straight to home', async ({ page }) => {
	await seed(page, { settings: { firstOpenDone: true } });
	await page.goto('/');
	await expect(button(page, 'btn.start')).toBeVisible();
	await expect(page).toHaveURL(/\/home$/);
	await expect(page.getByRole('heading', { name: say('s01.title') })).toHaveCount(0);
});

test('first-open: Filipino is kept after a reload and no English text is painted first', async ({ page }) => {
	await seed(page, { settings: { lang: 'fil', firstOpenDone: true } });
	// Every change to the page is written down with the html lang at that moment, from the first byte on.
	await page.addInitScript(() => {
		const seen: { lang: string; text: string }[] = [];
		(window as unknown as { seen: typeof seen }).seen = seen;
		new MutationObserver(() => seen.push({ lang: document.documentElement.lang, text: document.body?.innerText.trim() ?? '' })).observe(document, {
			subtree: true,
			childList: true,
			characterData: true,
			attributes: true
		});
	});
	for (const path of ['/home', '/settings']) {
		await page.goto(path);
		await page.reload();
		await expect(page.getByText(say(path === '/home' ? 'btn.start' : 's38.ins', 'fil'), { exact: true })).toBeVisible();
		const seen = await page.evaluate(() => (window as unknown as { seen: { lang: string; text: string }[] }).seen);
		expect(seen.some((s) => s.text !== '')).toBe(true);
		expect(seen.filter((s) => s.text !== '' && s.lang !== 'fil'), `${path}: text painted in another language`).toEqual([]);
	}
});

test('first-open: FR-16 FR-17 Settings changes every text and the stars stay', async ({ page }) => {
	await seed(page, { settings: { firstOpenDone: true }, best });
	await page.goto('/settings');
	await expect(page.getByRole('heading', { name: say('nav.settings') })).toBeVisible();
	await page.getByRole('radio', { name: say('lang.ceb') }).check();
	await expect(page.locator('html')).toHaveAttribute('lang', 'ceb');
	for (const key of ['s38.ins', 's38.lang', 's38.privacy', 'nav.home', 'nav.practice']) await expect(page.getByText(say(key, 'ceb')).first()).toBeVisible();
	for (const key of ['s38.ins', 's38.lang', 'nav.home', 'nav.practice']) await expect(page.getByText(say(key, 'en'), { exact: true })).toHaveCount(0);
	await page.reload();
	await expect(page.getByText(say('s38.ins', 'ceb'))).toBeVisible();
	expect(await storedBest(page)).toEqual([best]);
});

test('first-open: no Log in button on Welcome or Settings', async ({ page }) => {
	await page.goto('/');
	await page.getByRole('button', { name: /^English/ }).click();
	await expect(button(page, 's02.guest')).toBeVisible();
	await expect(button(page, 'btn.login')).toHaveCount(0);
	await page.goto('/settings');
	await expect(page.getByRole('heading', { name: say('nav.settings') })).toBeVisible();
	await expect(button(page, 'btn.login')).toHaveCount(0);
	// The Privacy notice row opens the notice to read, with only Back: no sign-up.
	await page.getByText(say('s38.privacy')).click();
	await expect(page).toHaveURL(/\/privacy$/);
	await expect(page.getByText(say('s03.read.ins'))).toBeVisible();
	await expect(button(page, 's03.agree')).toHaveCount(0);
	await button(page, 'btn.back').last().click();
	await expect(page).toHaveURL(/\/settings$/);
});

// S2's security line (design § 9; NFR-20): a guest sends nothing. Only the addresses are kept, in the failing message.
test('first-open: a whole first run makes no request except our own files (NFR-20)', async ({ page, context, baseURL }) => {
	const seen: Request[] = [];
	const sockets: string[] = []; // a WebSocket is not a request event
	context.on('request', (r) => seen.push(r));
	page.on('websocket', (ws) => sockets.push(ws.url()));
	await firstRun(page, 'ceb');
	await page.goto('/settings');
	await page.getByRole('radio', { name: say('lang.en') }).check();
	await expect(page.getByText(say('s38.ins'))).toBeVisible();
	await page.waitForLoadState('networkidle'); // a request sent just after the last tap is seen too
	expect(sockets, 'first-open: WebSockets opened').toEqual([]);
	const own = new URL(baseURL!).origin;
	const bad = seen.filter((r) => new URL(r.url()).origin !== own || r.method() !== 'GET' || r.resourceType() === 'ping');
	expect(seen.length).toBeGreaterThan(0);
	expect(bad.map((r) => `${r.method()} ${r.resourceType()} ${r.url()}`), 'first-open: requests that were not a GET to the own address').toEqual([]);
});
