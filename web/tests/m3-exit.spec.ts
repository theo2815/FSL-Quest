import type { Page } from '@playwright/test';
import { expect, openLesson, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { learnCards, pick, quiz, tapThrough, type Lang } from './lesson-play.ts';
import { offlineReady, say as sayAll } from './offline-fixture.ts';

// The M3 exit check (S3-32bw; vault _project/project-plan.md § 3, M3; FR-43, FR-42, NFR-20, NFR-28): the public learning
// flow works offline as a guest, in each of the 3 languages. The camera build's list holds one sign, sign-a, so Lesson 1
// has one camera step, which the stand-in matches; Practice camera items get "Skip for now" (FR-45).
const say = (key: string, lang: Lang, slots: Record<string, string | number> = {}) => sayAll(key, slots, lang);
const button = (page: Page, key: string, lang: Lang) => page.getByRole('button', { name: say(key, lang), exact: true });
const SIGNER = 'img.signer-photo, .signer[role=img]';
const NAMES: Record<Lang, string> = { en: 'English', fil: 'Filipino', ceb: 'Cebuano' };

/** Practice Shuffle to its end: every question answered right, every camera item skipped. */
async function practice(page: Page, lang: Lang) {
	await page.goto('/practice/shuffle');
	const done = page.getByRole('heading', { name: say('s37.done', lang) });
	const skip = page.getByRole('button', { name: say('btn.skip', lang) }); // its name goes on: "Counts as not passed"
	const next = button(page, 'btn.next', lang);
	for (;;) {
		await expect(done.or(skip).or(page.locator(SIGNER).first()).first()).toBeVisible();
		if (await done.isVisible()) return;
		if ((await skip.isVisible()) || !(await page.locator(SIGNER).first().isVisible())) {
			if (await skip.isVisible()) await skip.click({ timeout: 1000 }).catch(() => undefined); // a skip may move on before this tap lands: look again
			continue;
		}
		await pick(page, lang, true);
		await next.click();
		await expect(next).toHaveCount(0); // the next question or the end has no Next until it is answered
	}
}

for (const lang of ['en', 'fil', 'ceb'] as const) {
	test(`FR-43: M3 exit, offline in ${NAMES[lang]}`, async ({ page, context, baseURL }) => {
		test.slow(); // a whole lesson and a whole Practice session: a busy laptop can pass the default 30 s
		const otherHosts = await blockOtherHosts(context, baseURL!);
		await setStandIn(page, [{ kind: 'matched' }]);

		// (a) The first open: the language, a guest, Home; then the offline download.
		await page.goto('/');
		await page.getByRole('button', { name: new RegExp(`^${say(`lang.${lang}`, lang)}`) }).click();
		await button(page, 's02.guest', lang).click();
		await expect(page).toHaveURL(/\/home$/);
		await offlineReady(page);

		// (b) No network from here on.
		await context.setOffline(true);
		await page.reload();

		// (c) Lesson 1: Learn, the Quick Quiz, its Sign Check (sign-a matched), the summary.
		await openLesson(page, 'lesson-alphabet-1');
		await button(page, 'btn.start', lang).click();
		await learnCards(page, lang);
		await quiz(page, lang, () => true);
		await tapThrough(page.getByText(say('s15b.ins', lang)), button(page, 's15b.go', lang));
		await button(page, 's16.on', lang).click();
		await button(page, 'btn.start', lang).click();
		// Matched ends on Next. A miss (never expected here) skips to the summary, so the Mastered line below says so.
		const next = button(page, 'btn.next', lang);
		await expect(next.or(button(page, 'btn.tryagain', lang)).first()).toBeVisible();
		if (await next.isVisible()) await next.click();
		else {
			await page.getByRole('button', { name: say('btn.skip', lang) }).click();
			await button(page, 'btn.continue', lang).click();
		}
		await expect(page.getByText(say('s24.ins', lang))).toBeVisible();
		await expect(page.getByText(say('s15b.points', lang, { points: 50 }))).toBeVisible();
		await expect(page.getByText(say('stars.3', lang))).toBeVisible();
		await expect(page.getByText(say('s24.mastered', lang))).toBeVisible();
		await expect(page.locator('html')).toHaveAttribute('lang', lang);

		// (d) One Practice session to its end.
		await practice(page, lang);

		// (e) Progress lists Lesson 1's result.
		await page.goto('/progress');
		// 5 quiz answers x 10 + 1 camera item x 20 (numbers.json points); the summary's +50 is what the quiz result added.
		await expect(page.getByText(say('s35.points', lang, { n: 70 }), { exact: true })).toBeVisible();
		await expect(page.getByText(say('s35.stars', lang, { n: 3 }), { exact: true })).toBeVisible();

		// (f) Nothing left the app.
		expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
	});
}
