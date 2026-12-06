import type { Locator, Page, Request } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import common from '../../shared/text/common.json' with { type: 'json' };
import practice from '../../shared/text/practice.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, openLesson, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// Lesson 1 played in the built app, as a guest, from its intro to its summary (S2-10b; F-016, F-186, F-188; FR-31,
// NFR-40), and S2's security line: a guest run sends nothing anywhere (NFR-20).
const ID = 'lesson-alphabet-1';
const CARDS = 5;
type Lang = 'en' | 'fil' | 'ceb';
const TEXT = { ...common, ...practice, ...session } as Record<string, Record<Lang, string>>;
const say = (key: string, lang: Lang = 'en', slots: Record<string, string | number> = {}) =>
	TEXT[key][lang].replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));
const button = (page: Page, key: string, lang: Lang = 'en') => page.getByRole('button', { name: say(key, lang), exact: true });

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** The sign a stand-in box names: "Stand-in: Letter A" is Letter A. The quiz is played by reading it (S2 plan answer a). */
const signOf = (box: string, lang: Lang) => box.slice(say('s13.standin', lang, { sign: '' }).length);

async function learnCards(page: Page, lang: Lang, from = 1) {
	for (let n = from; n <= CARDS; n++) {
		await expect(page.getByText(say('s12a.count', lang, { n, total: CARDS }))).toBeVisible();
		await button(page, 'btn.next', lang).click();
	}
}

async function pick(page: Page, lang: Lang, right: boolean) {
	const sign = signOf((await page.getByRole('img', { name: say('s13.standin', lang, { sign: '' }) }).getAttribute('aria-label'))!, lang);
	await (right ? page.getByRole('button', { name: sign, exact: true }) : page.locator('li > button').filter({ hasNotText: sign }).first()).click();
}

/** A wrong board pairs each sign with the next sign's meaning, so every pair misses. */
async function match(page: Page, lang: Lang, right: boolean) {
	const boxes = await page.locator('li > button [role=img]').evaluateAll((els) => els.map((e) => e.getAttribute('aria-label')!));
	for (const [k, box] of boxes.entries()) {
		await page.locator('li > button').filter({ has: page.locator(`[role=img][aria-label="${box}"]`) }).click();
		await page.getByRole('button', { name: signOf(boxes[right ? k : (k + 1) % boxes.length], lang), exact: true }).click();
	}
}

/** Answers each quiz item right or wrong, as right(i) says, until the quiz result shows. */
async function quiz(page: Page, lang: Lang, right: (i: number) => boolean) {
	const next = button(page, 'btn.next', lang);
	const isPick = page.getByText(say('s13.ins', lang));
	const isMatch = page.getByText(say('s14.ins', lang));
	const result = button(page, 'btn.continue', lang).or(button(page, 's15a.retry', lang));
	for (let i = 0; ; i++) {
		await expect(isPick.or(isMatch).or(result).first()).toBeVisible();
		if (await result.isVisible()) return;
		await ((await isMatch.isVisible()) ? match : pick)(page, lang, right(i));
		await next.click();
		await expect(next).toHaveCount(0); // the next item or the result has no Next until it is answered
	}
}

/** The quiz result draws before its best result is saved, and a tap while the holder saves is dropped: tap again
 *  while the screen still shows. */
async function tapThrough(screen: Locator, tap: Locator) {
	await expect(async () => {
		if (await screen.isVisible()) await tap.click({ timeout: 1000 });
		await expect(screen).toBeHidden({ timeout: 1000 });
	}).toPass();
}

/** Opens Lesson 1 and plays it to its summary. */
async function playLesson(page: Page, lang: Lang = 'en', right: (i: number) => boolean = () => true) {
	await openLesson(page, ID);
	await button(page, 'btn.start', lang).click();
	await learnCards(page, lang);
	await quiz(page, lang, right);
	await tapThrough(page.getByText(say('s15c.ins', lang)), button(page, 'btn.continue', lang));
	await expect(page.getByText(say('s24.ins', lang))).toBeVisible();
}

/** Leaves the summary for Home (the start page until S2-21 gives /home). These tests open the lesson on a profile that
 *  never did the first open, so the start page sends on to the language choice (S2-19). */
async function leaveSummary(page: Page, lang: Lang = 'en') {
	await button(page, 'btn.continue', lang).click();
	await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
	await expect(page).toHaveURL(/\/language$/);
}

async function toCard3(page: Page) {
	await openLesson(page, ID);
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await button(page, 'btn.next').click();
	await expect(page.getByText(say('s12a.count', 'en', { n: 3, total: CARDS }))).toBeVisible();
}

test('lesson1: a guest plays Lesson 1 from the intro to the summary', async ({ page }) => {
	await playLesson(page);
	await expect(page.getByText(say('s15b.points', 'en', { points: 50 }))).toBeVisible();
	await leaveSummary(page);
});

test('lesson1: closing the tab at card 3 resumes at card 3', async ({ page, context }) => {
	await toCard3(page);
	await page.close();
	const again = await context.newPage();
	await openLesson(again, ID);
	await expect(again.getByText(say('s12a.count', 'en', { n: 3, total: CARDS }))).toBeVisible();
});

test('lesson1: the Back button of the browser leaves the lesson and opening the lesson again returns to the same card', async ({ page }) => {
	await page.goto('/');
	await toCard3(page);
	await page.goBack();
	await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
	await openLesson(page, ID);
	await expect(page.getByText(say('s12a.count', 'en', { n: 3, total: CARDS }))).toBeVisible();
});

test('lesson1: after the summary Back does not return to the finished lesson', async ({ page }) => {
	await page.goto('/');
	await playLesson(page);
	await leaveSummary(page);
	await page.goBack();
	await expect(page.getByRole('heading', { name: 'FSL QUEST' })).toBeVisible();
	await expect(page).not.toHaveURL(/\/lesson\//);
	// The finished run's row is gone: the lesson starts again at its intro.
	await openLesson(page, ID);
	await expect(button(page, 'btn.start')).toBeVisible();
});

test('lesson1: a quiz under 60 percent can be retried and a replay keeps the stars', async ({ page }) => {
	await openLesson(page, ID);
	await button(page, 'btn.start').click();
	await learnCards(page, 'en');
	await quiz(page, 'en', () => false);
	await expect(page.getByText(say('s15a.head'))).toBeVisible();
	await tapThrough(page.getByText(say('s15a.head')), button(page, 's15a.retry'));
	await quiz(page, 'en', () => true);
	await tapThrough(page.getByText(say('s15c.ins')), button(page, 'btn.continue'));
	await expect(page.getByText(say('stars.3'))).toBeVisible();
	await leaveSummary(page);
	// The replay passes with 3 of 5 (one star): the summary keeps the best, and adds no points.
	await playLesson(page, 'en', (i) => i < 3);
	await expect(page.getByText(say('s24b.best', 'en', { stars: say('stars.3') }))).toBeVisible();
	await expect(page.getByText(say('s24b.points'))).toBeVisible();
});

test('lesson1: the whole run works with the network off', async ({ page, context }) => {
	await page.goto('/');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await playLesson(page);
	await leaveSummary(page);
});

test('lesson1: the whole run works with refused storage', async ({ page }) => {
	await page.addInitScript(() => {
		IDBFactory.prototype.open = () => {
			throw new DOMException('refused', 'SecurityError');
		};
	});
	// Storage is really refused: a reload loses the card the run had reached.
	await toCard3(page);
	await openLesson(page, ID);
	await expect(button(page, 'btn.start')).toBeVisible();
	await playLesson(page);
	await leaveSummary(page);
});

for (const lang of ['fil', 'ceb'] as const) {
	test(`lesson1: the stored language shows through the run in ${lang}`, async ({ page }) => {
		await seed(page, { settings: { lang } });
		await playLesson(page, lang);
		await expect(page.locator('html')).toHaveAttribute('lang', lang);
		await leaveSummary(page, lang);
	});
}

test('lesson1: a lesson address that does not exist shows the missing page', async ({ page }) => {
	await openLesson(page, 'lesson-does-not-exist');
	await expect(page.getByText(say('lesson.missing.title'))).toBeVisible();
	await expect(button(page, 'btn.tohome')).toBeVisible();
});

// S2's security line (design § 9; NFR-20): a guest sends nothing. Only the addresses are kept, in the failing message.
test('guest run: every request of a whole Lesson 1 run is a GET to the page\'s own address', async ({ page, context, baseURL }) => {
	const seen: Request[] = [];
	const sockets: string[] = []; // a WebSocket is not a request event
	context.on('request', (r) => seen.push(r));
	page.on('websocket', (ws) => sockets.push(ws.url()));
	await playLesson(page);
	await leaveSummary(page);
	await playLesson(page); // and a replay, under the service worker by now
	await leaveSummary(page);
	await page.waitForLoadState('networkidle'); // a request sent just after the last step is seen too
	expect(sockets, 'guest run: WebSockets opened').toEqual([]);
	const own = new URL(baseURL!).origin;
	const bad = seen.filter((r) => new URL(r.url()).origin !== own || r.method() !== 'GET' || r.resourceType() === 'ping');
	expect(seen.length).toBeGreaterThan(0);
	expect(bad.map((r) => `${r.method()} ${r.resourceType()} ${r.url()}`), 'guest run: requests that were not a GET to the own address').toEqual([]);
});

test('guest run: a planted request to another host is caught', async ({ page }) => {
	// Under the service worker, which answers the page's requests itself: its own fetch must be stopped too.
	await page.goto('/');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await page.reload();
	expect(await page.evaluate(() => navigator.serviceWorker.controller !== null)).toBe(true);
	await page.evaluate(() => fetch('https://example.invalid/').catch(() => undefined));
	expect(otherHosts).toContain('https://example.invalid/');
	otherHosts = []; // caught: the check can fail, so afterEach is not asked to fail this test
});
