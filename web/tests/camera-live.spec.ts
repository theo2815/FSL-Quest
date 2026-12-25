// The live feed on the signing screen, on the stand-in's scripted feed (LH-4; F-471, F-472; FR-51).
import type { Page } from '@playwright/test';
import { expect, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { button, playToCamera, say } from './lesson-play.ts';

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

test("camera-live: F-471 after a can't-see answer the next try says No try used until the hand is seen, in the same frame", async ({ page }) => {
	await setStandIn(page, [
		{ kind: 'cant-see', reason: 'no-hand', live: [{ show: 'gone', ms: 1000 }] },
		{ kind: 'matched', live: [{ show: 'gone', ms: 2500 }, { show: 'away', ms: 2500 }, { show: 'match', ms: 1500 }] }
	]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();

	const cam = page.locator('[data-camera]');
	const strip = cam.locator('[data-strip]');
	const tag = cam.locator('.tag', { hasText: say('cam.notry') });
	await expect(cam).toHaveAttribute('data-camera', 'no-hands');
	await expect(strip).toHaveText(say('s20b.alert.nohand'));
	await expect(tag).toBeVisible();
	const frame = await cam.elementHandle();
	// F-482: while the strip says what it cannot see, the live no-hand cue puts no second copy in a bubble.
	await page.waitForTimeout(1500);
	// Read once, not retried: a retried count would pass as soon as the hand is back and the strip changes.
	expect(await cam.evaluate((el) => [el.getAttribute('data-camera'), el.querySelectorAll('.live-bubble').length])).toEqual(['no-hands', 0]);

	// The hand is back: the strip asks for the sign again and the tag shows the try, in the frame that was already there.
	await expect(cam).toHaveAttribute('data-camera', 'signing', { timeout: 10_000 });
	await expect(strip).toHaveText(say('s20.now', 'en', { sign: 'Letter A' }));
	await expect(cam.locator('.tag', { hasText: say('cam.try1', 'en', { n: 1, total: 3 }) })).toBeVisible();
	await expect(tag).toHaveCount(0);
	expect(await frame.evaluate((el) => el.isConnected), 'the camera frame stayed mounted').toBe(true);

	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
});

// Counts the skeleton's white and green pixels. Test code only: the app never reads its canvas back (FR-42).
const inks = (page: Page) =>
	page.locator('[data-camera] canvas.live-skeleton').evaluate((c: HTMLCanvasElement) => {
		const px = c.getContext('2d')!.getImageData(0, 0, c.width, c.height).data;
		let [white, green] = [0, 0];
		for (let i = 0; i < px.length; i += 4) {
			const [r, g, b, a] = [px[i], px[i + 1], px[i + 2], px[i + 3]];
			if (a < 250) continue;
			if (r > 240 && g > 240 && b > 240) white++;
			else if (Math.abs(r - 0x5f) < 12 && Math.abs(g - 0xbf) < 12 && Math.abs(b - 0x7a) < 12) green++;
		}
		return { white, green };
	});

test('camera-live: F-469 F-485 the skeleton sits in the picture layer of Ready and Signing, mirrored once, white until the hand matches', async ({
	page
}) => {
	await setStandIn(page, [{ kind: 'matched', live: [{ show: 'away', ms: 2500 }, { show: 'match', ms: 2500 }] }]);
	await playToCamera(page);
	await button(page, 's16.on').click();

	// Ready: one canvas inside the frame's picture layer, mirrored once by that layer. The stand-in has no stream, so no
	// video here: camera-picture.spec.ts counts the videos and their mirroring on a real stream, with this canvas beside them.
	const skeleton = page.locator('[data-camera] [data-camera-picture] canvas.live-skeleton');
	await expect(skeleton).toHaveCount(1);
	await expect(page.locator('[data-camera] canvas')).toHaveCount(1);
	const mirrors = () =>
		page.evaluate(() =>
			[...document.querySelectorAll('[data-camera] canvas')].map((el) => {
				let count = 0;
				for (let at: Element | null = el; at; at = at.parentElement) {
					if (getComputedStyle(at).transform === 'matrix(-1, 0, 0, 1, 0, 0)') count++;
					if (at.matches('[data-camera]')) break;
				}
				return count;
			})
		);
	expect(await mirrors()).toEqual([1]);
	// The stand-in sends frames only during a try, so Ready draws nothing yet (outside a try every frame is white: live.test.ts).
	expect(await inks(page)).toEqual({ white: 0, green: 0 });

	await button(page, 'btn.start').click();
	await expect(page.locator('[data-camera]')).toHaveAttribute('data-camera', 'signing');
	await expect(skeleton).toHaveCount(1);
	expect(await mirrors()).toEqual([1]);
	// Seen but not matching: white, with no glow.
	await expect.poll(async () => (await inks(page)).white).toBeGreaterThan(50);
	expect((await inks(page)).green).toBe(0);
	await expect(skeleton).not.toHaveClass(/matching/);
	// Matching: green, with the glow class.
	await expect(skeleton).toHaveClass(/matching/, { timeout: 10_000 });
	await expect.poll(async () => (await inks(page)).green).toBeGreaterThan(50);
	expect((await inks(page)).white).toBe(0);

	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
});

test('camera-live: FR-50 the drawn hand stays on the picture when the words change to "Hold it!"', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched', live: [{ show: 'away', ms: 1500 }, { show: 'match', ms: 2500 }] }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await expect(page.locator('[data-camera]')).toHaveAttribute('data-camera', 'signing');
	await expect.poll(async () => (await inks(page)).white).toBeGreaterThan(50);
	// What each painted frame showed, read in the task after it: whether a hand was drawn, and the words beside it.
	const shown = await page.locator('[data-camera] canvas.live-skeleton').evaluateHandle((c: HTMLCanvasElement) => {
		const seen: { hand: boolean; words: string }[] = [];
		const { port1, port2 } = new MessageChannel();
		port1.onmessage = () => {
			const words = document.querySelector('[data-camera] .live-bubble');
			if (!c.isConnected || words?.classList.contains('nice')) return; // the answer is in: the feed ends and the hand goes
			const px = c.getContext('2d')!.getImageData(0, 0, c.width, c.height).data;
			seen.push({ hand: px.some((v) => v > 0), words: words?.textContent?.trim() ?? '' });
			requestAnimationFrame(() => port2.postMessage(0));
		};
		port2.postMessage(0);
		return seen;
	});
	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
	const seen = await shown.jsonValue();
	const words = seen.map((s) => s.words);
	expect(words[0], 'watched from before the words changed').toBe('');
	expect(words.at(-1), 'watched until the answer').toBe(say('s20.live.hold'));
	expect(seen.flatMap((s, i) => (s.hand ? [] : [i])), `frames with no hand, of ${seen.length}`).toEqual([]);
});

test('camera-live: F-489 FR-129 the recorder shows no skeleton: its camera frame has no canvas', async ({ page }) => {
	await page.goto('/record');
	await expect(page.locator('main.recorder [data-camera]')).toBeVisible();
	await expect(page.locator('canvas, .live-skeleton')).toHaveCount(0);
});

test('camera-live: F-485 FR-50 the bubble, the spoken line and the ring follow the live cue, only during a try', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched', live: [{ show: 'gone', ms: 1500 }, { show: 'away', ms: 1500 }, { show: 'match', ms: 2000 }] }]);
	await playToCamera(page);
	await button(page, 's16.on').click();

	const cam = page.locator('[data-camera]');
	const bubble = cam.locator('.live-bubble');
	const ring = cam.locator('[data-ring] .hold-ring');
	const level = () => ring.evaluate((el) => Number(getComputedStyle(el).getPropertyValue('--ring')));
	// Ready, before the try: no ring, no bubble.
	await expect(cam).toHaveAttribute('data-camera', 'ready');
	await expect(cam.locator('[data-ring]')).toHaveCount(0);
	await expect(bubble).toHaveCount(0);

	await button(page, 'btn.start').click();
	await expect(cam).toHaveAttribute('data-camera', 'signing');
	await expect(ring).toHaveCount(1);
	// No hand: the bubble says so while the strip keeps asking for the sign; the ring stays empty.
	await expect(bubble).toHaveText(say('s20b.alert.nohand'));
	await expect(cam.locator('[data-strip]')).toHaveText(say('s20.now', 'en', { sign: 'Letter A' }));
	expect(await level()).toBe(0);
	// Seen, not matching: no bubble.
	await expect(bubble).toHaveCount(0, { timeout: 5_000 });
	// Every level the ring is given from here on.
	const levels = await ring.evaluateHandle((el) => {
		const seen: number[] = [];
		new MutationObserver(() => seen.push(Number((el as SVGElement).style.getPropertyValue('--ring')))).observe(el, { attributes: true });
		return seen;
	});
	// Matching: "Hold it!", the spoken line, and the real ring rises from the judge's run to full.
	await expect(bubble).toHaveText(say('s20.live.hold'), { timeout: 5_000 });
	await expect(cam.locator('[role="status"]')).toHaveText(say('s20.live.sayhold'));
	await expect.poll(level).toBeGreaterThan(0);
	await expect.poll(level, { timeout: 5_000 }).toBe(1);
	// "Hold it!" arrives while the ring fills: it must not blank it, not even for one frame (SC-SMARTER-2b).
	const seen = await levels.jsonValue();
	expect(seen).toContain(1); // the ring watched is the one that filled
	const filling = seen.slice(seen.findIndex((v) => v > 0), seen.indexOf(1));
	expect(filling.length).toBeGreaterThan(1);
	expect(filling).not.toContain(0);

	// After the answer: no ring and no "Hold it!" on the next screen.
	await expect(button(page, 'btn.next')).toBeVisible({ timeout: 10_000 });
	await expect(page.locator('.hold-ring')).toHaveCount(0);
	await expect(page.getByText(say('s20.live.hold'))).toHaveCount(0);
});

test('camera-live: F-473 F-476 a pass holds "Nice!" in the same frame, says Passed once, then opens the passed screen', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched', live: [{ show: 'match', ms: 1500 }] }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	const cam = page.locator('[data-camera]');
	await expect(cam).toHaveAttribute('data-camera', 'signing');
	const frame = await cam.elementHandle();

	// The answer, not the feed: "Nice!", the spoken "Passed", no ring, in the frame that was already there.
	await expect(cam.locator('.live-bubble.nice')).toHaveText(say('s20.live.nice'), { timeout: 10_000 });
	await expect(cam.locator('[role="status"]')).toHaveText(say('s20.live.saypassed'));
	await expect(cam.locator('[data-ring]')).toHaveCount(0);
	await expect(cam.locator('.live-confetti')).toHaveCount(1);
	expect(await frame.evaluate((el) => el.isConnected), 'the camera frame stayed mounted').toBe(true);
	await expect(button(page, 'btn.skip')).toBeVisible();

	// Then the passed screen opens by itself.
	await expect(button(page, 'btn.next')).toBeVisible();
	await expect(page.locator('.live-bubble, .live-confetti')).toHaveCount(0);
});

test('camera-live: F-473 FR-45 Skip for now during "Nice!" lands on the passed screen and the pass stands', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched', live: [{ show: 'match', ms: 1500 }] }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	// Tap Skip in the same moment "Nice!" appears, so the tap can never land after the moment ends.
	await page.evaluate((skip) => {
		new MutationObserver((_, obs) => {
			if (!document.querySelector('.live-bubble.nice')) return;
			obs.disconnect();
			[...document.querySelectorAll('button')].find((b) => b.textContent?.trim() === skip)?.click();
			document.body.dataset.skipped = '';
		}).observe(document.body, { childList: true, subtree: true });
	}, say('btn.skip'));
	await button(page, 'btn.start').click();
	await expect(page.locator('body')).toHaveAttribute('data-skipped', '', { timeout: 10_000 });

	// The passed screen, not the next step: the Skip recorded nothing.
	await expect(page.getByText(say('s21.word'), { exact: true })).toBeVisible();
	await expect(button(page, 'btn.next')).toBeVisible();
});
