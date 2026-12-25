// The camera picture never blinks (camera-blink; FR-50, FR-54). What is on screen is read at every animation frame. The
// picture: the ordinary build at 4173, with the real checker on a plain grey camera file, which shows no hand. The drawn
// hand: the stand-in's scripted frames in the camera test build, one frame every 40 ms.
import { writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import type { Page } from '@playwright/test';
import text from '../src/lib/features/signchecktest/text/signchecktest.json' with { type: 'json' };
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { button } from './lesson-play.ts';

// Its own file, as in camera-test-page.spec.ts: Chrome's own fake camera sometimes ends by itself.
const GREY = join(tmpdir(), 'fslq-blink-grey.y4m');
const frame = [Buffer.from('FRAME\n'), Buffer.alloc(640 * 480 * 1.5, 128)];
writeFileSync(GREY, Buffer.concat([Buffer.from('YUV4MPEG2 W640 H480 F30:1 Ip A1:1 C420\n'), ...frame, ...frame, ...frame]));
test.use({ launchOptions: { args: ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream', `--use-file-for-fake-video-capture=${GREY}`] } });

type Look = { screen: string; picture: boolean; hand: boolean; green: boolean; t: number };
type Watched = { __looks: Look[]; __videos: Set<HTMLVideoElement> };

/** From now on, one row for every animation frame that shows a camera frame. Numbers and marks only, no picture. */
const watch = (page: Page) =>
	page.evaluate(() => {
		const w = window as unknown as Watched;
		w.__looks = [];
		w.__videos = new Set();
		const small = Object.assign(document.createElement('canvas'), { width: 64, height: 48 }).getContext('2d', { willReadFrequently: true })!;
		const look = () => {
			requestAnimationFrame(look);
			const cam = document.querySelector<HTMLElement>('[data-camera]');
			if (!cam) return;
			const video = cam.querySelector('video');
			const hand = cam.querySelector<HTMLCanvasElement>('canvas.live-skeleton');
			if (video) w.__videos.add(video);
			small.clearRect(0, 0, 64, 48);
			if (hand?.width) small.drawImage(hand, 0, 0, 64, 48);
			w.__looks.push({
				screen: cam.dataset.camera!,
				// HAVE_CURRENT_DATA: the element has a picture to show.
				picture: !!video && video.readyState >= 2,
				hand: small.getImageData(0, 0, 64, 48).data.some((v) => v > 0),
				green: !!hand?.classList.contains('matching'),
				t: performance.now()
			});
		};
		requestAnimationFrame(look);
	});
const looks = (page: Page) => page.evaluate(() => (window as unknown as Watched).__looks);
/** The frames with no picture, and how many video elements showed one. */
const blanks = async (page: Page) => ({
	blank: (await looks(page)).filter((l) => !l.picture).map((l) => l.screen),
	videos: await page.evaluate(() => (window as unknown as Watched).__videos.size)
});
const playing = (page: Page) =>
	expect.poll(() => page.locator('[data-camera] video').evaluate((v: HTMLVideoElement) => v.readyState >= 2 && !v.paused), { timeout: 40_000 }).toBe(true);
/** Taps, and the video that was on screen lets go of the camera's picture within a second. */
async function letsGo(page: Page, tap: () => Promise<void>) {
	const video = (await page.locator('[data-camera] video').elementHandle());
	await tap();
	await expect.poll(() => video.evaluate((v: HTMLVideoElement) => v.srcObject), { timeout: 1000 }).toBeNull();
}
const lesson = { best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' } };

test.describe('the picture', () => {
	test.use({ baseURL: 'http://localhost:4173' });

	test('camera-blink: FR-50 the test page keeps its picture through a try, its result, Try again and Next letter', async ({ page }) => {
		test.slow();
		await page.goto('/sign-check-test');
		await button(page, 'btn.start').click();
		await playing(page);
		await watch(page);
		const result = page.locator('[data-result]');
		await expect(result).toHaveAttribute('data-result', 'no-hand', { timeout: 40_000 });
		await button(page, 'btn.tryagain').click();
		await expect(page.locator('[data-camera="signing"]')).toBeVisible();
		await page.getByRole('button', { name: text['sctest.next'].en, exact: true }).click();
		await expect(result).toHaveAttribute('data-result', 'no-hand', { timeout: 40_000 });
		expect(new Set((await looks(page)).map((l) => l.screen))).toEqual(new Set(['signing', 'ready']));
		expect(await blanks(page)).toEqual({ blank: [], videos: 1 });
		// The camera off: the picture is let go.
		await letsGo(page, () => page.getByRole('button', { name: text['sctest.off'].en, exact: true }).click());
	});

	test('camera-blink: FR-50 FR-54 a lesson keeps its picture from Ready into signing, and Skip for now lets it go', async ({ page }) => {
		test.slow();
		await seed(page, lesson);
		await page.goto('/lesson/lesson-alphabet-1/sign-check');
		await button(page, 's16.on').click();
		await expect(button(page, 'btn.start')).toBeVisible({ timeout: 40_000 });
		await playing(page);
		await watch(page);
		await button(page, 'btn.start').click();
		await expect.poll(async () => (await looks(page)).filter((l) => l.screen === 'signing').length).toBeGreaterThan(30);
		expect(new Set((await looks(page)).map((l) => l.screen))).toEqual(new Set(['ready', 'signing']));
		expect(await blanks(page)).toEqual({ blank: [], videos: 1 });
		await letsGo(page, () => button(page, 'btn.skip').click());
	});
});

test('camera-blink: FR-50 the drawn hand and its colour stay through one stray frame, and a hand that is gone leaves', async ({ page }) => {
	const stray = [{ show: 'gone', ms: 40 }, { show: 'match', ms: 280 }, { show: 'away', ms: 40 }, { show: 'match', ms: 280 }] as const;
	await seed(page, lesson);
	await setStandIn(page, [{ kind: 'not-matched', hint: 'light', live: [{ show: 'match', ms: 400 }, ...stray, ...stray, { show: 'gone', ms: 1500 }] }]);
	await page.goto('/lesson/lesson-alphabet-1/sign-check');
	await button(page, 's16.on').click();
	await expect(button(page, 'btn.start')).toBeVisible();
	await watch(page);
	await button(page, 'btn.start').click();
	await expect(button(page, 'btn.tryagain')).toBeVisible({ timeout: 10_000 });
	const seen = (await looks(page)).filter((l) => l.screen === 'signing');
	const turns = (key: 'hand' | 'green') => seen.filter((l, i) => i > 0 && l[key] !== seen[i - 1][key]).map((l) => l[key]);
	// Each comes once and goes once.
	expect({ hand: turns('hand'), green: turns('green') }).toEqual({ hand: [true, false], green: [true, false] });
	// Gone well before the 1.5 s with no hand are over.
	expect(seen.at(-1)!.t - seen.findLast((l) => l.hand)!.t).toBeGreaterThan(900);
});
