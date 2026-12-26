// Shared Playwright helpers for playing Lesson 1 in camera tests (S3-12a; reused by S3-12b, S3-12c, S3-14a).
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Locator, Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import common from '../../shared/text/common.json' with { type: 'json' };
import practice from '../../shared/text/practice.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, openLesson } from './app-fixture.ts';

const ID = 'lesson-alphabet-1';
const CARDS = 5;
export type Lang = 'en' | 'fil' | 'ceb';
const TEXT = { ...common, ...practice, ...session } as Record<string, Record<Lang, string>>;

export const say = (key: string, lang: Lang = 'en', slots: Record<string, string | number> = {}) =>
	TEXT[key][lang].replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));

export const button = (page: Page, key: string, lang: Lang = 'en') =>
	page.getByRole('button', { name: say(key, lang), exact: true });

type SignFile = { meaning: Record<Lang, string>; media?: { photo?: string; quizPhoto?: string } };
const SIGNS_DIR = join(import.meta.dirname, '../../shared/content/signs');
const PHOTO_SIGNS = new Map<string, Record<Lang, string>>();
for (const file of readdirSync(SIGNS_DIR)) {
	if (!file.endsWith('.json')) continue;
	const sign = JSON.parse(readFileSync(join(SIGNS_DIR, file), 'utf8')) as SignFile;
	for (const p of [sign.media?.quizPhoto, sign.media?.photo]) {
		if (p) PHOTO_SIGNS.set(p.startsWith('/') ? p : `/${p}`, sign.meaning);
	}
}
const SIGNER = 'img.signer-photo, .signer[role=img]';

/** The sign a quiz box shows: photo `src` mapped via `shared/content/signs/*.json`, or stand-in `aria-label` fallback. */
const signOf = (box: string, lang: Lang) => box.slice(say('s13.standin', lang, { sign: '' }).length);
const signFromAttrs = (src: string | null, label: string | null, lang: Lang) =>
	src ? PHOTO_SIGNS.get(src)![lang] : signOf(label!, lang);

export async function learnCards(page: Page, lang: Lang, from = 1) {
	for (let n = from; n <= CARDS; n++) {
		await expect(page.getByText(say('s12a.count', lang, { n, total: CARDS }))).toBeVisible();
		await button(page, 'btn.next', lang).click();
	}
}

export async function pick(page: Page, lang: Lang, right: boolean) {
	const box = page.locator(SIGNER).first();
	const [src, label] = await Promise.all([box.getAttribute('src'), box.getAttribute('aria-label')]);
	const sign = signFromAttrs(src, label, lang);
	await (right ? page.getByRole('button', { name: sign, exact: true }) : page.locator('li > button').filter({ hasNotText: sign }).first()).click();
}

/** A wrong board pairs each sign with the next sign's meaning, so every pair misses. */
export async function match(page: Page, lang: Lang, right: boolean) {
	const tiles = page.locator('li > button').filter({ has: page.locator(SIGNER) });
	const attrs = await tiles.locator(SIGNER).evaluateAll((els) =>
		els.map((e) => ({ src: e.getAttribute('src'), label: e.getAttribute('aria-label') }))
	);
	const signs = attrs.map(({ src, label }) => signFromAttrs(src, label, lang));
	for (let k = 0; k < signs.length; k++) {
		await tiles.nth(k).click();
		await page.getByRole('button', { name: signs[right ? k : (k + 1) % signs.length], exact: true }).click();
	}
}

/** Answers each quiz item right or wrong, as right(i) says, until the quiz result shows. */
export async function quiz(page: Page, lang: Lang, right: (i: number) => boolean) {
	const next = button(page, 'btn.next', lang);
	const isPick = page.getByText(say('s13.ins', lang));
	const isMatch = page.getByText(say('s14.ins', lang));
	const result = button(page, 'btn.continue', lang).or(button(page, 's15b.go', lang)).or(button(page, 's15a.retry', lang));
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
export async function tapThrough(screen: Locator, tap: Locator) {
	await expect(async () => {
		if (await screen.isVisible()) await tap.click({ timeout: 1000 });
		await expect(screen).toBeHidden({ timeout: 1000 });
	}).toPass();
}

/** Opens Lesson 1, completes Learn and Quick Quiz, and taps Go to Sign Check so the camera permission screen shows. */
export async function playToCamera(page: Page, lang: Lang = 'en'): Promise<void> {
	await openLesson(page, ID);
	await button(page, 'btn.start', lang).click();
	await learnCards(page, lang);
	await quiz(page, lang, () => true);
	await tapThrough(page.getByText(say('s15b.ins', lang)), button(page, 's15b.go', lang));
	await expect(button(page, 's16.on', lang)).toBeVisible();
}

/** The browser's own text size at 200%, which a media query's em follows too, on a 360 px wide phone. */
export async function bigText(page: Page, height = 800) {
	await page.setViewportSize({ width: 360, height });
	const cdp = await page.context().newCDPSession(page);
	await cdp.send('Page.setFontSizes', { fontSizes: { standard: 32 } });
}

/** The signing screen shows and its whole camera picture is on the screen, above Skip for now, with no scroll by the test. */
export async function cameraInView(page: Page) {
	const cam = page.locator('[data-camera]');
	await expect(cam).toHaveAttribute('data-camera', /^(signing|no-hands)$/, { timeout: 40_000 });
	const at = await cam.evaluate((el) => {
		// The bar has a box of its own only while it is pinned to the bottom.
		const bar = document.querySelector('[data-skip]')!.closest('.bar')!.getBoundingClientRect();
		const { top, bottom } = el.getBoundingClientRect();
		return { top, bottom, free: bar.height ? bar.top : innerHeight };
	});
	expect(at.top, 'the top of the picture is on the screen').toBeGreaterThanOrEqual(-1);
	expect(at.bottom, 'the picture ends above the buttons').toBeLessThanOrEqual(at.free);
}
