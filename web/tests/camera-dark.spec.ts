// The dark room (dark-room-message-1; FR-51, FR-45, FR-42): the real checker in the ordinary build at 4173, on a made-up
// camera whose light the test sets. A plain picture: no hand, and nobody's room.
import type { Page } from '@playwright/test';
import { expect, seed, test } from './app-fixture.ts';
import { blockOtherHosts, watchOwnBodies } from './gallery-checks.ts';
import { button, say } from './lesson-play.ts';

test.use({ baseURL: 'http://localhost:4173' });

let otherHosts: string[] = [];
let own: string[] = [];

test.beforeEach(async ({ context, page, baseURL }) => {
	test.slow();
	otherHosts = await blockOtherHosts(context, baseURL!);
	own = await watchOwnBodies(context, baseURL!);
	await page.addInitScript(() => {
		const w = window as unknown as { __light: number };
		w.__light = 20; // of 255: 0.08, under tooDarkBelow
		navigator.mediaDevices.getUserMedia = () => {
			const ctx = Object.assign(document.createElement('canvas'), { width: 640, height: 480 }).getContext('2d')!;
			const paint = () => {
				ctx.fillStyle = `rgb(${w.__light} ${w.__light} ${w.__light})`;
				ctx.fillRect(0, 0, 640, 480);
			};
			paint();
			setInterval(paint, 33);
			return Promise.resolve(ctx.canvas.captureStream(30));
		};
	});
});

test.afterEach(async ({ page }) => {
	await page.close();
	expect({ otherHosts, own }, 'nothing left the app').toEqual({ otherHosts: [], own: [] });
});

const light = (page: Page, value: number) => page.evaluate((v) => void ((window as unknown as { __light: number }).__light = v), value);
const message = (page: Page) => page.locator('[data-camera] .live-bubble.dark');

test('camera-dark: FR-51 a lesson says it is dark before Start and through the try, uses no try, and stops when there is light', async ({ page }) => {
	await seed(page, { best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' } });
	await page.goto('/lesson/lesson-alphabet-1/sign-check');
	await button(page, 's16.on').click();
	const cam = page.locator('[data-camera]');
	const heard = cam.locator('p.say[role="status"]');
	// Ready, no try running: seen and heard, with Start and Skip still there.
	await expect(message(page)).toHaveText(say('cam.dark'), { timeout: 40_000 });
	await expect(heard).toHaveText(say('cam.dark'));
	await expect(button(page, 'btn.start')).toBeEnabled();
	await expect(button(page, 'btn.skip')).toBeEnabled();

	await button(page, 'btn.start').click();
	await expect(cam).toHaveAttribute('data-camera', 'signing');
	await expect(message(page)).toBeVisible();
	// From here to the light: the same message, never taken away or said again.
	const changes = await cam.evaluateHandle((el) => {
		const seen: string[] = [];
		new MutationObserver((all) => {
			for (const m of all) {
				const at = m.target instanceof Element ? m.target : m.target.parentElement;
				if (at?.closest('.say')) seen.push('said');
				for (const n of [...m.removedNodes, ...m.addedNodes]) if (n instanceof Element && n.matches('.live-layer, .live-bubble')) seen.push('drawn');
			}
		}).observe(el, { childList: true, characterData: true, subtree: true });
		return seen;
	});
	// The try ends in the dark: the reason is the light, not the hand, and no try is used.
	await expect(cam).toHaveAttribute('data-camera', 'no-hands', { timeout: 20_000 });
	await expect(cam.locator('[data-strip]')).toHaveText(say('s20b.alert.toodark'));
	await expect(cam.locator('.tag', { hasText: say('cam.notry') })).toBeVisible();
	await expect(message(page)).toBeVisible();
	expect(await changes.jsonValue()).toEqual([]);

	await light(page, 150);
	await expect(message(page)).toHaveCount(0);
	await expect(heard).not.toHaveText(say('cam.dark'));
	await expect(cam.locator('[data-strip]')).toHaveText(say('s20.now', 'en', { sign: 'Letter A' }));
	await expect(cam.locator('.tag', { hasText: say('cam.try1', 'en', { n: 1, total: 3 }) })).toBeVisible();
	await button(page, 'btn.skip').click();
	await expect(page.getByText(say('s19.word', 'en', { sign: 'Letter B' }), { exact: true })).toBeVisible();
});

test('camera-dark: FR-51 the test page says it too, gives too dark as the reason, and no hand once there is light', async ({ page }) => {
	await page.goto('/sign-check-test');
	await button(page, 'btn.start').click();
	const result = page.locator('[data-result]');
	await expect(message(page)).toHaveText(say('cam.dark'), { timeout: 40_000 });
	await expect(result).toHaveAttribute('data-result', 'too-dark', { timeout: 20_000 });
	await expect(result).toContainText(say('s20b.alert.toodark'));
	// The try is over and the camera is still on: so is the message.
	await expect(message(page)).toBeVisible();
	await light(page, 150);
	await expect(message(page)).toHaveCount(0);
	await button(page, 'btn.tryagain').click();
	await expect(result).toHaveAttribute('data-result', 'no-hand', { timeout: 20_000 });
	await expect(message(page)).toHaveCount(0);
});

for (const lang of ['en', 'fil', 'ceb'] as const)
	test(`camera-dark: FR-45 at 200% text on a 360 by 800 phone Start and Skip for now stay in view, with the message on and off (${lang})`, async ({ page }) => {
		await page.setViewportSize({ width: 360, height: 800 });
		// The browser's own text size, which a media query's em follows too.
		const cdp = await page.context().newCDPSession(page);
		await cdp.send('Page.setFontSizes', { fontSizes: { standard: 32 } });
		await seed(page, { settings: { lang }, best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' } });
		await page.goto('/lesson/lesson-alphabet-1/sign-check');
		// No scroll by the test: the page is where the learner finds it.
		const inView = async (...keys: string[]) => {
			for (const key of keys) await expect(button(page, key, lang)).toBeInViewport({ ratio: 1 });
		};
		await inView('s16.on', 'btn.skip');
		await button(page, 's16.on', lang).click();
		await expect(message(page)).toHaveCount(1, { timeout: 40_000 });
		await inView('btn.start', 'btn.skip');
		await light(page, 150);
		await expect(message(page)).toHaveCount(0);
		await inView('btn.start', 'btn.skip');
		await light(page, 20);
		await expect(message(page)).toHaveCount(1);
		await button(page, 'btn.start', lang).click();
		await expect(page.locator('[data-camera]')).toHaveAttribute('data-camera', 'signing');
		await inView('btn.skip');
		await button(page, 'btn.skip', lang).click();
		await expect(page.getByText(say('s19.word', lang, { sign: { en: 'Letter B', fil: 'Letrang B', ceb: 'Letra B' }[lang] }), { exact: true })).toBeVisible();
		await inView('btn.start', 'btn.skip');
	});
