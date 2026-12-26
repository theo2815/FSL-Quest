// The camera picture is in view when signing starts (camera-into-view-web; FR-45, NFR-25), with the stand-in checker.
// The other modes are in camera-modes.spec.ts.
import type { Page } from '@playwright/test';
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { bigText, button, cameraInView, type Lang } from './lesson-play.ts';

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** Sign Check later up to its Ready screen; the try sees no hand after 1.5 s, and the next one goes on for a minute. */
async function toReady(page: Page, lang: Lang = 'en') {
	await seed(page, { settings: { lang }, best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' } });
	await setStandIn(page, [
		{ kind: 'cant-see', reason: 'no-hand', live: [{ show: 'away', ms: 1500 }] },
		{ kind: 'matched', live: [{ show: 'gone', ms: 60_000 }] }
	]);
	await page.goto('/lesson/lesson-alphabet-1/sign-check');
	await button(page, 's16.on', lang).click();
	await expect(button(page, 'btn.start', lang)).toBeEnabled();
}
const camera = (page: Page) => page.locator('[data-camera]');
const scrolled = (page: Page) => page.evaluate(() => Math.round(scrollY));

for (const lang of ['en', 'fil', 'ceb'] as const)
	test(`camera-in-view: NFR-25 at 200% text the picture is in view when signing starts, once, and Skip works (${lang})`, async ({ page }) => {
		await bigText(page);
		await toReady(page, lang);
		await button(page, 'btn.start', lang).focus();
		await page.evaluate(() => {
			const w = window as unknown as { __at: number[] };
			w.__at = [];
			addEventListener('scroll', () => w.__at.push(Math.round(scrollY)));
			addEventListener('focusin', () => w.__at.push(-1));
		});
		await page.keyboard.press('Enter');
		await cameraInView(page);
		const at = await scrolled(page);
		expect(at, 'the picture was below the first screenful').toBeGreaterThan(0);
		// One jump: no glide while the try runs, and nothing took the keyboard focus (-1).
		expect((await page.evaluate(() => (window as unknown as { __at: number[] }).__at)).filter((v) => v !== at), 'one jump').toEqual([]);
		// The learner scrolls away: nothing pulls the page back, not even when the words on the picture change.
		await page.mouse.move(180, 300);
		await page.mouse.wheel(0, -4000);
		await expect.poll(() => scrolled(page)).toBe(0);
		await expect(camera(page)).toHaveAttribute('data-camera', 'no-hands');
		await page.waitForTimeout(300);
		expect(await scrolled(page), 'the learner stays where they scrolled').toBe(0);
		await expect(button(page, 'btn.skip', lang)).toBeInViewport({ ratio: 1 });
		await button(page, 'btn.skip', lang).click();
		await expect(page).toHaveURL(/\/course\/alphabet$/);
	});

test('camera-in-view: NFR-25 a picture taller than the room above the buttons shows its top', async ({ page }) => {
	await bigText(page, 580);
	await toReady(page, 'fil');
	await button(page, 'btn.start', 'fil').click();
	await expect(camera(page)).toHaveAttribute('data-camera', /^(signing|no-hands)$/);
	const box = await camera(page).evaluate((el) => ({ top: el.getBoundingClientRect().top, bottom: el.getBoundingClientRect().bottom, bar: document.querySelector('[data-skip]')!.getBoundingClientRect().top }));
	expect(box.bottom, 'the picture is taller than the room').toBeGreaterThan(box.bar);
	expect(Math.abs(box.top)).toBeLessThanOrEqual(1);
});

for (const [name, width, height] of [['at normal text', 360, 800], ['at normal text', 360, 640], ['at normal text', 1366, 768], ['at normal text', 800, 600], ['at normal text', 800, 360], ['at 200% text, the picture in view already,', 360, 1700]] as const)
	test(`camera-in-view: ${name} the app never moves the page (${width} by ${height})`, async ({ page }) => {
		if (height === 1700) await bigText(page, height);
		else await page.setViewportSize({ width, height });
		await toReady(page);
		// The browser itself shifts the page a little when one screen takes the other's place, so the app's own moves are counted.
		await page.evaluate(() => {
			const w = window as unknown as { __moves: number };
			w.__moves = 0;
			Element.prototype.scrollIntoView = () => void w.__moves++;
		});
		await button(page, 'btn.start').click();
		await expect(camera(page)).toHaveAttribute('data-camera', /^(signing|no-hands)$/);
		if (height === 1700) await cameraInView(page);
		await page.waitForTimeout(300);
		expect(await page.evaluate(() => (window as unknown as { __moves: number }).__moves)).toBe(0);
	});
