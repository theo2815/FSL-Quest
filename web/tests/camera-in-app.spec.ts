// The way out of a browser inside another app (in-app-browser-guide; FR-42, FR-45, FR-46), under real browser names of
// Messenger: told once at the first page, before a camera step and in place of the camera problem words, and never in
// the way of a camera that works or of a plain browser. The camera test build: its stand-in checker answers as scripted.
import type { Page } from '@playwright/test';
import account from '../../shared/text/account.json' with { type: 'json' };
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts, LANGS, lookProblems, watchOwnBodies } from './gallery-checks.ts';
import { button, say, type Lang } from './lesson-play.ts';

const IPHONE = 'Mozilla/5.0 (iPhone; CPU iPhone OS 10_2_1 like Mac OS X) AppleWebKit/602.4.6 (KHTML, like Gecko) Mobile/14D27 [FBAN/MessengerForiOS;FBAV/124.0.0.50.70;FBBV/63293619;FBDV/iPhone7,1;FBMD/iPhone;FBSN/iOS;FBSV/10.2.1;FBSS/3;FBCR/Viettel;FBID/phone;FBLC/vi_VN;FBOP/5;FBRV/0]';
const ANDROID = 'Mozilla/5.0 (Linux; Android 6.0.1; SM-A910F Build/MMB29M; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/58.0.3029.83 Mobile Safari/537.36 [FB_IAB/MESSENGER;FBAV/120.0.0.14.84;]';
const PLAIN = 'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36';

const CAMERA_STEP = '/lesson/lesson-alphabet-1/sign-check';
const best = { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' };
const guide = (page: Page) => page.locator('[data-in-app-guide]');
const sheet = (page: Page, lang: Lang = 'en') => page.getByRole('dialog', { name: say('inapp.title', lang) });
const line = (page: Page, key: string, lang: Lang = 'en') => guide(page).getByText(say(key, lang));
const told = { shown: ['in-app-guide'] };
/** With REVIEW set, a picture for the owner. */
const shot = async (page: Page, name: string) => {
	if (process.env.REVIEW) await page.screenshot({ path: `../review/${process.env.REVIEW}/web/${name}.png`, fullPage: true });
};

/** The look checks of a lesson page, whose missing <title> is older than this guide. */
const look = async (page: Page) => (await lookProblems(page, 'body')).filter((p) => !p.startsWith('document-title'));

let otherHosts: string[] = [];
let own: string[] = [];

test.use({ viewport: { width: 360, height: 740 }, hasTouch: true });
test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
	own = await watchOwnBodies(context, baseURL!);
});
test.afterEach(async ({ page }) => {
	await page.close();
	expect({ otherHosts, own }, 'nothing left the app').toEqual({ otherHosts: [], own: [] });
});

/** The camera permission of a finished lesson, with the given stored settings. */
async function cameraStep(page: Page, settings: object = told) {
	await seed(page, { settings: { firstOpenDone: true, ...settings }, best });
	await page.goto(CAMERA_STEP);
	await expect(button(page, 's16.on', (settings as { lang?: Lang }).lang)).toBeVisible();
}

test.describe('Messenger on iPhone', () => {
	test.use({ userAgent: IPHONE });

	for (const lang of LANGS)
		test(`in-app: the first page after the language choice tells the way out once, in ${lang}`, async ({ page, baseURL }) => {
			await page.goto('/');
			await expect(page).toHaveURL(/\/language$/);
			await expect(guide(page)).toHaveCount(0);
			await page.getByRole('button', { name: new RegExp(`^${say(`lang.${lang}`)}`) }).click();
			await expect(sheet(page, lang)).toBeVisible();
			await expect(page).toHaveURL(/\/welcome$/);
			await expect(line(page, 'inapp.step.menu', lang)).toBeVisible();
			await expect(line(page, 'inapp.progress', lang)).toBeVisible();
			await expect(guide(page).locator('.link')).toHaveText(baseURL!); // the other browser asks for the language too
			await expect(button(page, 'inapp.open', lang)).toHaveCount(0); // an iPhone page cannot do it
			await expect(button(page, 'btn.notnow', lang)).toBeFocused();
			expect(await lookProblems(page, 'dialog')).toEqual([]);
			await shot(page, `first-visit-iphone-${lang}`);
			await button(page, 'btn.notnow', lang).click();
			await expect(sheet(page, lang)).toHaveCount(0);
			await page.reload();
			await expect(page.getByRole('button').first()).toBeVisible();
			await expect(guide(page)).toHaveCount(0);
		});

	test('in-app: Copy link copies this page, and says so; where the app refuses, the old way copies it', async ({ page, context, baseURL }) => {
		await context.grantPermissions(['clipboard-read', 'clipboard-write', 'camera']);
		await cameraStep(page);
		await guide(page).getByText(say('inapp.how'), { exact: true }).click();
		const read = () => page.evaluate(() => navigator.clipboard.readText());
		for (const refused of [false, true]) {
			await page.evaluate(() => navigator.clipboard.writeText('-'));
			if (refused) await page.evaluate(() => (navigator.clipboard.writeText = () => Promise.reject(new DOMException('no', 'NotAllowedError'))));
			await button(page, 'inapp.copy').click();
			await expect(guide(page).getByRole('status')).toHaveText(say('inapp.copied'));
			expect(await read()).toBe(baseURL + CAMERA_STEP);
		}
		await page.evaluate(() => (document.execCommand = () => false));
		await button(page, 'inapp.copy').click();
		await expect(guide(page).getByRole('status')).toHaveText(say('inapp.notcopied'));
		expect(await page.evaluate(() => getSelection()!.toString())).toBe(baseURL + CAMERA_STEP);
	});

	for (const lang of LANGS)
		test(`in-app: before the camera the guide is short, in ${lang}, and a camera that works goes on`, async ({ page }) => {
			await setStandIn(page, []);
			await cameraStep(page, { lang, ...told });
			await expect(line(page, 'inapp.why', lang)).toBeVisible();
			await expect(line(page, 'inapp.step.menu', lang)).toHaveCount(0);
			await expect(button(page, 'btn.skip', lang)).toBeEnabled();
			expect(await look(page)).toEqual([]);
			await shot(page, `before-camera-iphone-${lang}`);
			await button(page, 's16.on', lang).click();
			await expect(button(page, 'btn.start', lang)).toBeVisible();
			await expect(guide(page)).toHaveCount(0);
		});

	const FAILED = [
		['refused', 's17b.msg.blocked', true],
		['blocked', 's17b.msg.blocked', false],
		['missing', 's17b.msg', true],
		['in-use', undefined, true],
		['load', undefined, true],
		['too-old', undefined, false],
		['stopped', undefined, true]
	] as const;
	for (const [failStart, words, again] of FAILED)
		test(`in-app: FR-45 a camera problem (${failStart}) shows the way out, and Skip for now stays`, async ({ page }) => {
			await setStandIn(page, [], { failStart });
			await cameraStep(page);
			await button(page, 's16.on').click();
			await expect(line(page, 'inapp.step.menu')).toBeVisible();
			if (words) await expect(page.getByText(say(words), { exact: true })).toHaveCount(0);
			await expect(button(page, 'btn.tryagain')).toHaveCount(again ? 1 : 0);
			expect(await look(page)).toEqual([]);
			await shot(page, `problem-${failStart}-iphone-en`);
			await button(page, 'btn.skip').click();
			await expect(guide(page)).toHaveCount(0);
		});

	for (const [failStart, words, kept] of [['refused', 's17b.msg.blocked', 0], ['load', 's18b.failed.load', 1]] as const)
		test(`in-app: the test page has the guide before the camera and after a problem (${failStart}), and Back stays`, async ({ page }) => {
			await seed(page, { settings: { firstOpenDone: true, ...told } });
			await setStandIn(page, [], { failStart });
			await page.goto('/sign-check-test');
			await expect(line(page, 'inapp.why')).toBeVisible();
			await button(page, 'btn.start').click();
			await expect(line(page, 'inapp.step.menu')).toBeVisible();
			await expect(page.getByText(say(words), { exact: true })).toHaveCount(kept);
			await expect(button(page, 'btn.back')).toBeVisible();
			await shot(page, `test-page-${failStart}-iphone-en`);
		});

	test('in-app: on Home the browser warning waits for the guide, one sheet at a time', async ({ page }) => {
		await seed(page, { settings: { firstOpenDone: true, browserWarned: false }, best });
		await page.goto('/home');
		await expect(sheet(page)).toBeVisible();
		await expect(page.locator('dialog[open]')).toHaveCount(1);
		await page.keyboard.press('Escape');
		await expect(page.getByRole('dialog', { name: account['s08.title'].en })).toBeVisible();
		await expect(sheet(page)).toHaveCount(0);
	});
});

test.describe('Messenger on Android', () => {
	test.use({ userAgent: ANDROID });

	test('in-app: Open in browser asks the phone for this same page, and the steps are there if nothing opens', async ({ page, baseURL }) => {
		await cameraStep(page);
		await shot(page, 'before-camera-android-en');
		await page.evaluate(() => {
			(window as unknown as { navigation: EventTarget }).navigation.addEventListener('navigate', (e) => {
				(window as unknown as { asked: string }).asked = (e as Event & { destination: { url: string } }).destination.url;
				e.preventDefault();
			});
		});
		await button(page, 'inapp.open').click();
		await expect.poll(() => page.evaluate(() => (window as unknown as { asked?: string }).asked)).toBe(`intent://${new URL(baseURL!).host}${CAMERA_STEP}#Intent;scheme=http;end`);
		await guide(page).getByText(say('inapp.else'), { exact: true }).click();
		await expect(line(page, 'inapp.step.menu')).toBeVisible();
	});

	test('in-app: the first visit, for the pictures, and a page with no network', async ({ page, context }) => {
		await seed(page, { settings: { firstOpenDone: true } });
		await page.goto('/home');
		await expect(sheet(page)).toBeVisible();
		await context.setOffline(true);
		await expect(button(page, 'inapp.open')).toBeVisible();
		expect(await lookProblems(page, 'dialog')).toEqual([]);
		await shot(page, 'first-visit-android-en');
	});
});

test.describe('plain Chrome on Android', () => {
	test.use({ userAgent: PLAIN });

	test('in-app: a plain browser never sees the guide, and keeps its own camera words', async ({ page }) => {
		await setStandIn(page, [], { failStart: 'refused' });
		await seed(page, { settings: { firstOpenDone: true }, best });
		await page.goto('/home');
		await expect(page.getByRole('button').first()).toBeVisible();
		await expect(guide(page)).toHaveCount(0);
		await page.goto(CAMERA_STEP);
		await expect(button(page, 's16.on')).toBeVisible();
		await expect(guide(page)).toHaveCount(0);
		await button(page, 's16.on').click();
		await expect(page.getByText(say('s17b.msg.blocked'), { exact: true })).toBeVisible();
		await expect(guide(page)).toHaveCount(0);
	});
});
