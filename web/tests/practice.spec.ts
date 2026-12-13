import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import lesson1 from '../../shared/content/lessons/lesson-alphabet-1.json' with { type: 'json' };
import lesson2 from '../../shared/content/lessons/lesson-alphabet-2.json' with { type: 'json' };
import common from '../../shared/text/common.json' with { type: 'json' };
import practice from '../../shared/text/practice.json' with { type: 'json' };
import progress from '../../shared/text/progress.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// Practice and Progress in the built app, as a guest (S2-25; F-023, F-037, F-048, F-183; FR-65 to FR-69). Every request
// stays on our own address (NFR-20). The build has the website's camera letters on and no camera (S3-31aw), so every
// camera item gets "Skip for now" (FR-45).
const TEXT = { ...common, ...practice, ...progress, ...session } as Record<string, { en: string }>;
const say = (key: string, slots: Record<string, string | number> = {}) => TEXT[key].en.replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));
const NOW = '2026-12-06T09:00:00.000Z';
const best1 = { id: 'lesson-alphabet-1', quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW };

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

/** Answers the question on screen right or wrong, taps Next, and gives the sign it asked. */
async function answer(page: Page, right: boolean): Promise<string> {
	const box = page.locator(SIGNER).first();
	const [src, label] = await Promise.all([box.getAttribute('src'), box.getAttribute('aria-label')]);
	const sign = signFromAttrs(src, label);
	await (right ? page.getByRole('button', { name: sign, exact: true }) : page.locator('li > button').filter({ hasNotText: sign }).first()).click();
	const next = page.getByRole('button', { name: say('btn.next'), exact: true });
	await next.click();
	await expect(next).toHaveCount(0); // the next question or the end has no Next until it is answered
	return sign;
}

/** Plays the set at the address to its end, `right(i)` saying how to answer question i and skipping every camera item;
 *  gives the signs asked. */
async function play(page: Page, path: string, right: (i: number) => boolean): Promise<string[]> {
	await page.goto(path);
	const done = page.getByRole('heading', { name: say('s37.done') });
	const skip = page.getByRole('button', { name: say('btn.skip') }); // its name goes on: "Counts as not passed"
	const signs: string[] = [];
	for (let i = 0; ; i++) {
		await expect(done.or(skip).or(page.locator(SIGNER).first()).first()).toBeVisible();
		if (await done.isVisible()) return signs;
		if (await skip.isVisible() || !(await page.locator(SIGNER).first().isVisible())) {
			if (await skip.isVisible()) await skip.click({ timeout: 1000 }).catch(() => undefined); // a skip may move on before this tap lands: look again
			i--; // a camera item is not a question
			continue;
		}
		signs.push(await answer(page, right(i)));
	}
}

const review = (page: Page) => page.getByRole('button', { name: say('s31b.review') });

test('practice: a fresh guest sees Lesson 1 as not played and the other lessons absent', async ({ page }) => {
	await page.goto('/practice');
	const row = page.getByRole('button', { name: lesson1.name.en });
	await expect(row).toContainText(say('s36.new'));
	await expect(page.getByRole('button', { name: lesson2.name.en })).toHaveCount(0);
	await expect(review(page)).toHaveCount(0); // no mistakes yet
});

test('practice: Review my mistakes after a wrong quiz answer lists that sign, and a right answer clears it', async ({ page }) => {
	const [missed] = await play(page, '/practice/shuffle', (i) => i !== 0);
	await page.goto('/practice');
	await expect(review(page)).toContainText(say('s36.review.text', { n: 1 }));
	await review(page).click();
	const missedSrc = [...PHOTO_SIGNS.entries()].find(([, name]) => name === missed)?.[0];
	const missedCard = missedSrc
		? page.locator(`img.signer-photo[src="${missedSrc}"]`)
		: page.getByRole('img', { name: say('s13.standin', { sign: missed }) });
	await expect(missedCard).toBeVisible();
	expect(await answer(page, true)).toBe(missed);
	await page.goto('/practice');
	await expect(page.getByText(say('s36b.title'))).toBeVisible();
	await expect(review(page)).toHaveCount(0);
});

test('practice: a whole shuffle changes no star, point or badge on Progress', async ({ page }) => {
	await seed(page, { best: best1, badges: { id: 'first', earnedAt: NOW } });
	await page.goto('/progress');
	await expect(page.getByText(say('s35.p', { n: 11 }))).toBeVisible();
	const before = await page.locator('main').innerText();
	await play(page, '/practice/shuffle', () => true);
	await page.goto('/progress');
	await expect(page.getByText(say('s35.p', { n: 11 }))).toBeVisible();
	expect(await page.locator('main').innerText()).toBe(before);
});

test('practice: the end shows how many signs left the mistakes and returns to the list', async ({ page }) => {
	await play(page, '/practice/shuffle', (i) => i > 1); // two misses
	await play(page, '/practice/mistakes', () => true);
	await expect(page.getByText(say('s37.cleared', { n: 2 }))).toBeVisible();
	await page.getByRole('button', { name: say('s37.back') }).click();
	await expect(page).toHaveURL(/\/practice$/);
	await expect(review(page)).toHaveCount(0);
});

test('progress: the card percent matches the quest map after Lesson 1', async ({ page }) => {
	await seed(page, { best: best1 });
	await page.goto('/course/alphabet');
	const marks = page.locator('.mark[data-status]');
	await expect(marks.first()).toBeVisible();
	const done = await page.locator('.mark[data-status="completed"], .mark[data-status="mastered"]').count();
	const percent = Math.floor((done * 100) / (await marks.count()));
	expect(percent).toBe(11);
	await page.goto('/progress');
	await expect(page.getByText(say('s35.p', { n: percent }))).toBeVisible();
});

test("practice: a locked lesson's replay address goes back to the list", async ({ page }) => {
	for (const path of ['/practice/lesson/lesson-alphabet-3', '/practice/lesson/no-such-lesson', '/practice/no-such-kind']) {
		await page.goto(path);
		await expect(page, path).toHaveURL(/\/practice$/);
	}
	const notes = await page.evaluate(
		() =>
			new Promise<number>((done) => {
				const open = indexedDB.open('fsl-quest');
				open.onsuccess = () => {
					const count = open.result.transaction('notes').objectStore('notes').count();
					count.onsuccess = () => (open.result.close(), done(count.result));
				};
			})
	);
	expect(notes, 'a refused address writes nothing').toBe(0);
});
