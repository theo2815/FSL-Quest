import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import common from '../../shared/text/common.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { bigText, cameraInView } from './lesson-play.ts';

// The Final Quest's camera item in the camera stand-in build (S3-13a; F-193, F-423; FR-38, FR-45): it comes after the
// quiz items and before the result. The build's camera list holds one sign, so the quest is 19 quiz items + 1 camera item.
// A Challenge needs two camera signs in its topic, so its camera item is proved by challenge.holder.test.ts only.
const TEXT = { ...common, ...session } as Record<string, { en: string }>;
const say = (key: string, slots: Record<string, string | number> = {}) => TEXT[key].en.replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));
const button = (page: Page, key: string) => page.getByRole('button', { name: say(key), exact: true });

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL, page }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
	await seed(page, { settings: { lang: 'en', firstOpenDone: true } });
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

type SignFile = { meaning: { en: string }; media?: { photo?: string; quizPhoto?: string } };
const SIGNS_DIR = join(import.meta.dirname, '../../shared/content/signs');
const PHOTO_SIGNS = new Map<string, string>();
for (const file of readdirSync(SIGNS_DIR)) {
	if (!file.endsWith('.json')) continue;
	const sign = JSON.parse(readFileSync(join(SIGNS_DIR, file), 'utf8')) as SignFile;
	for (const p of [sign.media?.quizPhoto, sign.media?.photo]) {
		if (p) PHOTO_SIGNS.set(p.startsWith('/') ? p : `/${p}`, sign.meaning.en);
	}
}
const SIGNER = 'img.signer-photo, .signer[role=img]';

/** The sign a quiz box shows: photo `src` mapped via `shared/content/signs/*.json`, or stand-in `aria-label` fallback. */
const signOf = (box: string) => box.slice(say('s13.standin', { sign: '' }).length);
const signFromAttrs = (src: string | null, label: string | null) => (src ? PHOTO_SIGNS.get(src)! : signOf(label!));

async function pick(page: Page, right: boolean) {
	const box = page.locator(SIGNER).first();
	const [src, label] = await Promise.all([box.getAttribute('src'), box.getAttribute('aria-label')]);
	const sign = signFromAttrs(src, label);
	await (right ? page.getByRole('button', { name: sign, exact: true }) : page.locator('li > button').filter({ hasNotText: sign }).first()).click();
}

/** A wrong board pairs each sign with the next sign's meaning, so every pair misses. */
async function match(page: Page, right: boolean) {
	const tiles = page.locator('li > button').filter({ has: page.locator(SIGNER) });
	const attrs = await tiles.locator(SIGNER).evaluateAll((els) => els.map((e) => ({ src: e.getAttribute('src'), label: e.getAttribute('aria-label') })));
	const signs = attrs.map(({ src, label }) => signFromAttrs(src, label));
	for (let k = 0; k < signs.length; k++) {
		await tiles.nth(k).click();
		await page.getByRole('button', { name: signs[right ? k : (k + 1) % signs.length], exact: true }).click();
	}
}

/** Opens the address, taps Start (a practice set has none) and answers `right` items right, until a result or the camera
 * permission shows. */
async function play(page: Page, path: string, right: number, start = true) {
	await page.goto(path);
	if (start) await button(page, 'btn.start').click();
	const next = button(page, 'btn.next');
	const isPick = page.getByText(say('s13.ins'));
	const isMatch = page.getByText(say('s14.ins'));
	const result = page.getByText(say('s24.ins')).or(page.getByText(say('s28c.ins'))).or(page.getByText(say('s31a.ins'))).or(page.getByText(say('s31b.ins'))).or(page.getByText(say('s16.title')));
	let items = 0;
	for (let i = 0; ; i++) {
		await expect(isPick.or(isMatch).or(result).first()).toBeVisible();
		if (await result.isVisible()) return items;
		await ((await isMatch.isVisible()) ? match : pick)(page, i < right);
		await next.click();
		items++;
		await expect(next).toHaveCount(0); // the next item or the result has no Next until it is answered
	}
}

const anyResult = (page: Page) => page.getByText(say('s31a.ins')).or(page.getByText(say('s31b.ins')));

test('camera-modes: FR-38 the Final Quest asks the camera item after its 19 quiz items and draws the result after it', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	expect(await play(page, '/final-quest/final-alphabet', 19)).toBe(19);
	await expect(page.getByText(say('s16.title'))).toBeVisible();
	await expect(anyResult(page)).toHaveCount(0);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(page.getByText(say('s31a.line', { n: 20, total: 20 }))).toBeVisible();
});

test('camera-modes: FR-38 Skip for now on the camera item still ends in a result', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	expect(await play(page, '/final-quest/final-alphabet', 19)).toBe(19);
	await page.getByRole('button', { name: say('btn.skip') }).click(); // its name goes on: "Counts as not passed"
	await expect(page.getByText(say('s31a.line', { n: 19, total: 20 }))).toBeVisible();
});

test('camera-modes: FR-69 a practice replay of Lesson 1 asks the camera item after its questions and then ends', async ({ page }) => {
	const passedAt = '2026-12-06T09:00:00.000Z';
	await seed(page, { best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt } });
	await setStandIn(page, [{ kind: 'matched' }]);
	expect(await play(page, '/practice/lesson/lesson-alphabet-1', 5, false)).toBe(5);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(button(page, 's37.back')).toBeVisible();
});

// The camera picture is in view when signing starts at 200% text (camera-into-view-web, NFR-25), in the other modes.
const LONG_TRY = [{ kind: 'matched' as const, live: [{ show: 'away' as const, ms: 60_000 }] }];

test('camera-modes: NFR-25 at 200% text the Final Quest starts signing with the camera in view', async ({ page }) => {
	await setStandIn(page, LONG_TRY);
	await play(page, '/final-quest/final-alphabet', 19);
	await bigText(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await cameraInView(page);
});

test('camera-modes: NFR-25 at 200% text Practice starts signing with the camera in view', async ({ page }) => {
	await seed(page, { best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' } });
	await setStandIn(page, LONG_TRY);
	await play(page, '/practice/lesson/lesson-alphabet-1', 5, false);
	await bigText(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await cameraInView(page);
});

test.describe('the ordinary build, whose camera list has the signs of a Challenge', () => {
	test.use({ baseURL: 'http://localhost:4173' });
	test('camera-modes: NFR-25 at 200% text a Challenge starts signing with the camera in view', async ({ page }) => {
		test.slow(); // the real checker loads
		await play(page, '/challenge/challenge-alphabet-1', 10);
		await bigText(page);
		await button(page, 's16.on').click();
		await button(page, 'btn.start').click({ timeout: 40_000 });
		await cameraInView(page);
	});
});
