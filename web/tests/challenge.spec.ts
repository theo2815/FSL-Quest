import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import lesson4 from '../../shared/content/lessons/lesson-alphabet-4.json' with { type: 'json' };
import certificate from '../../shared/text/certificate.json' with { type: 'json' };
import common from '../../shared/text/common.json' with { type: 'json' };
import progress from '../../shared/text/progress.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// A Challenge and a Final Quest played in the built app, as a guest (S2-23; F-022, F-061; FR-31, FR-35, FR-37, FR-38,
// FR-48, FR-56, FR-58, FR-63). The build has the website's camera letters on and no camera (S3-31aw), so every camera
// item gets "Skip for now" (FR-45). Every request stays on our own address (NFR-20).
const TEXT = { ...certificate, ...common, ...progress, ...session } as Record<string, { en: string }>;
const say = (key: string, slots: Record<string, string | number> = {}) => TEXT[key].en.replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));
const button = (page: Page, key: string) => page.getByRole('button', { name: say(key), exact: true });
const NOW = '2026-12-06T09:00:00.000Z';
const passed = (id: string) => ({ id, quiz: 16, stars: 2, points: 160, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW });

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
const signFromAttrs = (src: string | null, label: string | null) =>
	src ? PHOTO_SIGNS.get(src)! : signOf(label!);

async function pick(page: Page, right: boolean) {
	const box = page.locator(SIGNER).first();
	const [src, label] = await Promise.all([box.getAttribute('src'), box.getAttribute('aria-label')]);
	const sign = signFromAttrs(src, label);
	await (right ? page.getByRole('button', { name: sign, exact: true }) : page.locator('li > button').filter({ hasNotText: sign }).first()).click();
}

/** A wrong board pairs each sign with the next sign's meaning, so every pair misses. */
async function match(page: Page, right: boolean) {
	const tiles = page.locator('li > button').filter({ has: page.locator(SIGNER) });
	const attrs = await tiles.locator(SIGNER).evaluateAll((els) =>
		els.map((e) => ({ src: e.getAttribute('src'), label: e.getAttribute('aria-label') }))
	);
	const signs = attrs.map(({ src, label }) => signFromAttrs(src, label));
	for (let k = 0; k < signs.length; k++) {
		await tiles.nth(k).click();
		await page.getByRole('button', { name: signs[right ? k : (k + 1) % signs.length], exact: true }).click();
	}
}

/** Opens the address, taps Start, answers `right` quiz items right and the rest wrong, and skips every camera item,
 *  until the result shows. */
async function play(page: Page, path: string, right: number) {
	await page.goto(path);
	await button(page, 'btn.start').click();
	const next = button(page, 'btn.next');
	const isPick = page.getByText(say('s13.ins'));
	const isMatch = page.getByText(say('s14.ins'));
	const skip = page.getByRole('button', { name: say('btn.skip') }); // its name goes on: "Counts as not passed"
	const result = page.getByText(say('s24.ins')).or(page.getByText(say('s28c.ins'))).or(page.getByText(say('s31a.ins'))).or(page.getByText(say('s31b.ins')));
	for (let i = 0; ; i++) {
		await expect(isPick.or(isMatch).or(skip).or(result).first()).toBeVisible();
		if (await result.isVisible()) return;
		if (await skip.isVisible() || !(await isPick.or(isMatch).first().isVisible())) {
			if (await skip.isVisible()) await skip.click({ timeout: 1000 }).catch(() => undefined); // a skip may move on before this tap lands: look again
			i--; // a camera item is not a quiz item
			continue;
		}
		await ((await isMatch.isVisible()) ? match : pick)(page, i < right);
		await next.click();
		await expect(next).toHaveCount(0); // the next item or the result has no Next until it is answered
	}
}

/** A stored best row, read from the app's IndexedDB. */
const bestRow = (page: Page, id: string) =>
	page.evaluate(
		(id) =>
			new Promise<Record<string, unknown> | undefined>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const get = open.result.transaction('best').objectStore('best').get(id);
					get.onsuccess = () => (open.result.close(), done(get.result as Record<string, unknown> | undefined));
				};
			}),
		id
	);

test('FR-35: a guest finishes the Alphabet Challenge, skipping its camera items, and the next stop opens', async ({ page }) => {
	await play(page, '/challenge/challenge-alphabet-1', 10);
	await expect(page.getByText(say('s28b.title'))).toBeVisible(); // Completed, not Mastered: its camera item was skipped (FR-48)
	await expect(page.getByText(say('s24.opened', { lesson: lesson4.name.en }))).toBeVisible();
	await button(page, 'btn.continue').click();
	await expect(page).toHaveURL(/\/lesson\/lesson-alphabet-4$/);
});

test('challenge: a replay with a worse score keeps the best stars and points', async ({ page }) => {
	await play(page, '/challenge/challenge-alphabet-1', 10);
	await expect(page.getByText(say('s15b.points', { points: 100 }))).toBeVisible();
	await button(page, 'btn.continue').click();
	await play(page, '/challenge/challenge-alphabet-1', 6);
	await expect(page.getByText(say('s28b.title'))).toBeVisible();
	await expect(page.getByText(say('s15b.points', { points: 100 }))).toHaveCount(0); // a worse replay adds no points (FR-56)
	expect(await bestRow(page, 'challenge-alphabet-1')).toMatchObject({ quiz: 10, stars: 3, points: 100, completed: true });
});

test('FR-38: a guest who skips all 5 camera items in the Alphabet Final Quest gets 15 of 20 (75%) and does not pass', async ({ page }) => {
	await play(page, '/final-quest/final-alphabet', 15);
	await expect(page.getByText(say('s31b.title'))).toBeVisible();
	await expect(page.getByText(say('s31b.ins'))).toBeVisible();
	await expect(page.getByText(say('s31b.count', { n: 15, total: 20, need: 16 }))).toBeVisible();
	await expect(page.getByText(say('s31b.skipped', { n: 5 }))).toBeVisible();
	await expect(page.getByText(say('badge.alpha'), { exact: true })).toHaveCount(0);
	await expect(page.getByText(say('s31a.cert'))).toHaveCount(0);
});

test('final-quest: a guest passes the Health Final Quest and sees a badge and the line that the certificate needs an account', async ({ page }) => {
	await play(page, '/final-quest/final-health', 15); // no camera sign in Health
	await expect(page.getByText(say('s21.word'))).toBeVisible();
	await expect(page.getByText(say('badge.health'), { exact: true })).toBeVisible();
	await expect(page.getByText(say('s33.need'))).toBeVisible();
	await expect(page.getByText(say('s31a.cert'))).toHaveCount(0);
});

test('final-quest: the last Final Quest shows two badges', async ({ page }) => {
	// The other three are passed, and Alphabet Master was earned with its own.
	await seed(page, {
		best: ['final-alphabet', 'final-everyday', 'final-school'].map(passed),
		badges: { id: 'alpha', earnedAt: NOW }
	});
	await play(page, '/final-quest/final-health', 15);
	await expect(page.getByText(say('badge.health'), { exact: true })).toBeVisible();
	await expect(page.getByText(say('badge.quest'), { exact: true })).toBeVisible();
	await expect(page.getByText(say('badge.alpha'), { exact: true })).toHaveCount(0);
});

test('final-quest: the certificate address shows no sign-up button', async ({ page }) => {
	await seed(page, { best: passed('final-alphabet') });
	await page.goto('/certificate?card=alphabet');
	await expect(page.getByText(say('s33.need'))).toBeVisible();
	await expect(button(page, 'btn.notnow')).toBeVisible();
	await expect(page.getByRole('button', { name: say('btn.signup') })).toHaveCount(0);
});

test('final-quest: the start screen shows no Sign up button', async ({ page }) => {
	await page.goto('/final-quest/final-alphabet');
	await expect(button(page, 'btn.start')).toBeVisible();
	await expect(page.getByRole('button', { name: say('btn.signup') })).toHaveCount(0);
});
