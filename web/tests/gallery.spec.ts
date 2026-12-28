import { expect, test, type Locator, type Page } from '@playwright/test';
import { globSync, readFileSync } from 'node:fs';
import classes from '../../shared/text/classes.json' with { type: 'json' };
import common from '../../shared/text/common.json' with { type: 'json' };
import home from '../../shared/text/home.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { blockOtherHosts, CHECKS, FIXTURES, galleryEntries, LANGS, phoneScreens, runChecks } from './gallery-checks.ts';

// Runs against the gallery build (playwright.config.ts, project gallery). Every test fails if a request left the app.
let otherHosts: string[] = [];
test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});
test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

const entries = galleryEntries();

test('the gallery index lists every entry', async ({ page }) => {
	await page.goto('/gallery');
	// The gallery is loaded after the page itself (a dynamic import): wait for its index, as runChecks waits for an entry.
	await page.locator('main.index').waitFor();
	const listed = await page.locator('[data-entry-link]').evaluateAll((links) => links.map((a) => a.getAttribute('data-entry-link')));
	expect(listed.sort()).toEqual(entries.map((e) => e.path).sort());
});

// Every check on every entry, in each language (the languages check). Each problem is also kept as an annotation
// named after its check, so tools/verify.py can print one line per check.
for (const entry of entries) {
	for (const lang of LANGS) {
		test(`${entry.path} (${lang})`, async ({ page }) => {
			const found = await runChecks(page, entry, lang);
			const problems = CHECKS.flatMap((check) => found[check].map((p) => `${check}: ${p}`));
			for (const check of CHECKS) for (const p of found[check]) test.info().annotations.push({ type: check, description: p });
			expect(problems).toEqual([]);
		});
	}
}

// The self-test: each check must pass on the good fixture and find its planted mistake on the bad one.
test('self-test: every check passes on the good fixture', async ({ page }) => {
	const found = await runChecks(page, FIXTURES.good, 'en');
	for (const check of CHECKS) expect.soft(found[check], `${check} on the good fixture`).toEqual([]);
});

test('self-test: NFR-23 NFR-24 NFR-25 NFR-26 NFR-27 NFR-37 every check fails on the bad fixture', async ({ page }) => {
	const found = await runChecks(page, FIXTURES.bad, 'en');
	for (const check of CHECKS) {
		for (const p of found[check]) test.info().annotations.push({ type: `found ${check}`, description: p });
		expect.soft(found[check].length, `${check} must find its planted mistake on the bad fixture`).toBeGreaterThan(0);
	}
});

// Bao (CH-11B): the art loads from the offline bundle, the first cues play once, reduced motion keeps the still and
// the words and action beside Bao work with Bao hidden.
const MASCOT = '/gallery/ui/Mascot';
const bao = JSON.parse(readFileSync(new URL('../../shared/animations/bao/catalog.json', import.meta.url), 'utf-8')) as {
	assets: { bodies: Record<string, string>; faces: Record<string, string> };
};
const loadedArt = (page: Page) =>
	page.evaluate(async () => {
		const imgs = [...document.querySelectorAll<HTMLImageElement>('[data-entry] [data-mascot] img')];
		await Promise.all(imgs.map((img) => img.decode().catch(() => undefined)));
		return imgs.map((img) => ({ src: img.currentSrc, ok: img.naturalWidth > 0 }));
	});

test('bao: every still, portrait and Blink loads with the network off, and so do the travel sheets', async ({ page, context }) => {
	await page.goto(MASCOT);
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await page.reload();
	await page.locator('[data-entry]').waitFor();
	const art = await loadedArt(page);
	expect(art.filter((a) => !a.ok), 'pictures that did not load offline').toEqual([]);
	// A built file keeps its name and adds a hash: mascot-hello.svg becomes mascot-hello.<hash>.svg.
	const stem = (file: string) => file.replace(/^.*\/|\.\w+$/g, '');
	const files = [...Object.values(bao.assets.bodies), ...Object.values(bao.assets.faces)];
	const missing = files.filter((f) => !art.some((a) => new URL(a.src).pathname.includes(`/${stem(f)}.`)));
	expect(missing, 'catalog pictures the gallery entry does not show').toEqual([]);
	// The sheets are drawn only on the lesson island (CH-11F), but they are in the offline bundle already.
	const sheets = globSync('build-gallery/_app/immutable/assets/bao-*-sheet.*.png', { cwd: new URL('..', import.meta.url) });
	expect(sheets.length, 'the walk and swim sheets in the gallery build').toBe(2);
	const urls = sheets.map((s) => s.replace(/\\/g, '/').replace(/^build-gallery/, ''));
	const served = await page.evaluate((paths) => Promise.all(paths.map(async (p) => (await fetch(p)).ok)), urls);
	expect(served, 'the sheets served offline').toEqual([true, true]);
});

test('bao: Hello, Hooray and Wait play once with full motion, and Blink is one brief frame', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	await page.goto(MASCOT);
	await page.locator('[data-entry]').waitFor();
	const found = await page.evaluate(() => {
		const anims = document.getAnimations().filter((a) => ((a.effect as KeyframeEffect).target)?.closest('[data-mascot]'));
		const cueOf = (a: Animation) => ((a.effect as KeyframeEffect).target as Element).closest('[data-cue]')?.getAttribute('data-cue');
		const blink = document.querySelector<HTMLElement>('[data-cue="hello-tilt"] .blink')!;
		const blinkAnim = anims.find((a) => (a.effect as KeyframeEffect).target === blink)!;
		const total = blinkAnim.effect!.getComputedTiming().endTime as number;
		let shown = 0;
		blinkAnim.pause();
		for (let at = 0; at < total; at += 10) {
			blinkAnim.currentTime = at;
			if (getComputedStyle(blink).opacity === '1') shown += 10;
		}
		blinkAnim.finish();
		return {
			cues: [...new Set(anims.map(cueOf))].sort(),
			once: anims.every((a) => a.effect!.getComputedTiming().iterations === 1),
			shown,
			total,
			afterBlink: getComputedStyle(blink).opacity
		};
	});
	expect(found.cues).toEqual(['hello-tilt', 'hooray-hop', 'wait-glance']);
	expect(found.once, 'every cue plays once').toBe(true);
	expect(found.shown, 'Blink shows').toBeGreaterThan(0);
	expect(found.shown, 'Blink is brief').toBeLessThanOrEqual(found.total / 4);
	expect(found.afterBlink, 'the open eyes are back after Blink').toBe('0');
	// Then everything stops: nothing loops.
	await expect.poll(() => page.evaluate(() => document.getAnimations().filter((a) => a.playState === 'running').length), { timeout: 3000 }).toBe(0);
});

test('bao: with reduced motion the body and face stay still from the first paint', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await page.goto(MASCOT);
	await page.locator('[data-entry]').waitFor();
	expect(await page.evaluate(() => document.getAnimations().length), 'animations under reduced motion').toBe(0);
	const blinks = page.locator('[data-entry] [data-mascot] .blink');
	expect(await blinks.count()).toBeGreaterThan(0);
	for (const b of await blinks.all()) await expect(b).toHaveCSS('opacity', '0');
	expect((await loadedArt(page)).filter((a) => !a.ok)).toEqual([]);
});

test('bao: with Bao hidden, the words and the action beside him still work', async ({ page }) => {
	await page.goto(`${MASCOT}?character=off`);
	await page.locator('[data-entry]').waitFor();
	await expect(page.locator('[data-entry] [data-mascot]').first()).toBeHidden();
	await expect(page.locator('[data-entry] [data-instruction]')).toBeVisible();
	const action = page.locator('[data-entry] button');
	await expect(action).toBeEnabled();
	await action.click();
	await expect(page.locator('[data-entry] [data-instruction]')).toBeVisible();
});

// Field (UB-14): an error shows only after the user leaves the field, never while typing or on first open (NFR-33).
test('field: the error shows only after the user leaves the field', async ({ page }) => {
	await page.goto('/gallery/ui/Field');
	await page.locator('[data-entry]').waitFor();
	const input = page.getByRole('textbox', { name: 'Class name', exact: true });
	const error = page.locator('[data-entry]').getByText('Type a name for your class.');
	await expect(error).toBeHidden();
	await input.focus();
	await input.fill('');
	await expect(error, 'not while the user is still in the field').toBeHidden();
	await input.blur();
	await expect(error).toBeVisible();
	await expect(input).toHaveAttribute('aria-invalid', 'true');
});

// A name (AF-10, audit pattern 16): the class and lesson names sit in a one-line box with no resize handle, and the
// name stays as typed (FR-20) except that it never takes a line break: Enter adds none, a pasted break becomes a space.
test('field: a class or lesson name is one line, with no line break', async ({ page }) => {
	for (const [mockup, label] of [['scr-72a', 'Class name'], ['scr-79a', 'Lesson name']]) {
		await page.goto(`/gallery/screen/${mockup}`);
		const box = page.locator('[data-entry]').getByRole('textbox', { name: label, exact: true });
		const typed = await box.inputValue();
		const look = await box.evaluate((el) => ({ height: el.getBoundingClientRect().height, resize: getComputedStyle(el).resize }));
		expect(look.resize, `${mockup}: no resize handle`).toBe('none');
		expect(look.height, `${mockup}: one line tall, the 48 px target`).toBeLessThanOrEqual(48.5);
		await box.press('End');
		await box.press('Enter');
		await box.pressSequentially('2');
		await expect(box, `${mockup}: Enter adds no line break`).toHaveValue(`${typed}2`);
		await box.fill('Grade 9\nFSL Club');
		await expect(box, `${mockup}: a pasted line break becomes a space`).toHaveValue('Grade 9 FSL Club');
		// A phone keyboard's Enter can skip keydown: the break mid-name becomes a space and the cursor stays there.
		await box.evaluate((el: HTMLTextAreaElement) => el.setSelectionRange(7, 7));
		await page.keyboard.insertText('\n');
		await page.keyboard.insertText('X');
		await expect(box, `${mockup}: the cursor stays where the break was`).toHaveValue('Grade 9 X FSL Club');
	}
});

// The AF-10 follow-up: the name box fills its column as the long box did before AF-10; where a browser lacks
// field-sizing (Firefox) a long name still shows whole; and an Enter that ends an IME composition is let through.
test('field: a name box fills its column, shows a long name whole, and lets a composing Enter through', async ({ page }) => {
	for (const [mockup, label] of [['scr-72a', 'Class name'], ['scr-79a', 'Lesson name']]) {
		await page.setViewportSize({ width: 1366, height: 900 });
		await page.goto(`/gallery/screen/${mockup}`);
		const box = page.locator('[data-entry]').getByRole('textbox', { name: label, exact: true });
		const fill = await box.evaluate((el) => {
			const column = el.closest('.field')!.parentElement!;
			const pad = getComputedStyle(column);
			return { box: el.getBoundingClientRect().width, column: column.clientWidth - parseFloat(pad.paddingLeft) - parseFloat(pad.paddingRight) };
		});
		expect.soft(fill.box, `${mockup}: the name box fills its column at 1366`).toBeGreaterThanOrEqual(fill.column - 1);
		const composing = await box.evaluate((el) =>
			el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', isComposing: true, bubbles: true, cancelable: true }))
		);
		expect.soft(composing, `${mockup}: a composing Enter is not cancelled`).toBe(true);
		// As in a browser without field-sizing: the box must still grow to show the whole name.
		await page.setViewportSize({ width: 320, height: 800 });
		await page.addStyleTag({ content: 'textarea { field-sizing: fixed !important; }' });
		await box.fill('Grade 9 Filipino Sign Language Club of the Morning Section A');
		const seen = await box.evaluate((el) => ({ scroll: el.scrollHeight, client: el.clientHeight }));
		expect.soft(seen.scroll, `${mockup}: without field-sizing the whole name shows`).toBeLessThanOrEqual(seen.client);
	}
});

// ProgressBar and SignCard (AF-11, audit L203, L206, L392): every bar is drawn at least 12 px tall, a short count
// shows one segment per step, the words above a bar are in ink, and Pause says its word.
test('progress and sign card: a 12 px bar, segments for a count, ink words, Pause in words', async ({ page }) => {
	await page.goto('/gallery/ui/ProgressBar');
	const bars = page.locator('[data-entry] progress');
	await bars.first().waitFor();
	const look = await bars.evaluateAll((els) =>
		els.map((el) => ({
			height: el.getBoundingClientRect().height,
			drawn: getComputedStyle(el).appearance,
			max: Number(el.getAttribute('max')),
			mask: getComputedStyle(el).maskImage,
			words: el.getAttribute('aria-labelledby') ? getComputedStyle(document.getElementById(el.getAttribute('aria-labelledby')!)!).color : null
		}))
	);
	const ink = await page.evaluate(() => getComputedStyle(document.body).getPropertyValue('--p-ink'));
	const [r, g, b] = [1, 3, 5].map((i) => parseInt(ink.trim().slice(i, i + 2), 16));
	expect(look.length, 'bars in the ProgressBar entry').toBe(5);
	for (const bar of look) {
		expect(bar.drawn, "drawn by hand, not the browser's thin line").toBe('none');
		expect(bar.height, 'at least 12 px tall').toBeGreaterThanOrEqual(12);
		expect(bar.mask !== 'none', `segments only for a short count (max ${bar.max})`).toBe(bar.max <= 20);
		if (bar.words) expect(bar.words, 'the words above the bar are in ink').toBe(`rgb(${r}, ${g}, ${b})`);
	}
	await page.goto('/gallery/ui/SignCard');
	const pause = page.locator('[data-entry]').getByRole('button', { name: 'Pause' }).first();
	await expect(pause, 'Pause shows its word').toHaveText('Pause');
});

// RewardBurst (UB-15): with full motion it plays once, then everything stops; it never loops (NFR-23).
test('burst: plays once with full motion, then stops', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	await page.goto('/gallery/ui/RewardBurst');
	await page.locator('[data-entry]').waitFor();
	const found = await page.evaluate(() => {
		const anims = document.getAnimations().filter((a) => ((a.effect as KeyframeEffect).target as Element)?.closest('[data-entry]'));
		return { count: anims.length, once: anims.every((a) => a.effect!.getComputedTiming().iterations === 1) };
	});
	expect(found.count, 'the burst moves with full motion').toBeGreaterThan(0);
	expect(found.once, 'every part of the burst plays once').toBe(true);
	await expect.poll(() => page.evaluate(() => document.getAnimations().filter((a) => a.playState === 'running').length), { timeout: 3000 }).toBe(0);
});

// The review pictures (AF-2, the audit's pattern 22): a phone picture is taken one screen at a time, and the tab bar
// pinned to the bottom of each screen hides no strip of the page.
test('pictures: the phone screens cover the whole page, and the tab bar hides no strip', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 800 });
	// The art and the fonts come after the load event, as on a slow machine: phoneScreens must wait for them.
	await page.route(/\.(svg|ttf)$/, async (route) => {
		await new Promise((done) => setTimeout(done, 500));
		await route.fallback();
	});
	await page.goto('/gallery/screen/scr-52', { waitUntil: 'commit' });
	await page.locator('[data-entry]').waitFor();
	const tops = await phoneScreens(page);
	await page.waitForFunction(() => [...document.images].every((img) => img.complete));
	const bar = (await page.locator('[data-entry]').getByRole('navigation').boundingBox())!;
	const end = await page.evaluate(() => document.documentElement.scrollHeight - innerHeight);
	expect(tops.length, 'SCR-52 is longer than one phone screen').toBeGreaterThan(1);
	expect(tops[0]).toBe(0);
	expect(tops.at(-1), 'the last screen ends at the bottom of the page').toBe(end);
	for (let i = 1; i < tops.length; i++) {
		expect(tops[i] - tops[i - 1], `screen ${i + 1} starts where the tab bar covered screen ${i}`).toBeLessThanOrEqual(800 - bar.height);
	}
	// A sheet taller than the screen scrolls inside itself: its screens reach its last button.
	await page.goto('/gallery/screen/scr-88b');
	await page.locator('[data-entry]').waitFor({ state: 'attached' });
	const sheetTops = await phoneScreens(page);
	const sheetEnd = await page.evaluate(() => {
		const sheet = document.querySelector('dialog:modal')!;
		return sheet.scrollHeight - sheet.clientHeight;
	});
	expect(sheetEnd, 'the SCR-88b sheet is taller than a phone screen').toBeGreaterThan(0);
	expect(sheetTops.at(-1), 'the last screen ends at the bottom of the sheet').toBe(sheetEnd);
});

// SCR-52 (AF-36, audit L819, L822): a next step that comes from a class names the class, a course's does not; on the
// class card the due work is bold and the rest body weight, so it stands out from what opens later and "Ready offline" (FR-81, FR-119).
test('class card on Home: the next step names its class, and the due work is bold', async ({ page }) => {
	await page.goto('/gallery/screen/scr-52');
	const entry = page.locator('[data-entry]');
	await entry.waitFor();
	await expect(entry.getByRole('region', { name: 'Greetings' })).toContainText('Your next step in Grade 9 FSL Club');
	const weights = await entry
		.getByRole('button', { name: /Grade 9 FSL Club/ })
		.locator('[data-status]')
		.evaluateAll((marks) => marks.map((m) => `${m.getAttribute('data-status')} ${getComputedStyle(m).fontWeight}`));
	expect(weights).toEqual(['not-started 700', 'not-open 400', 'downloaded 400']);
	await page.goto('/gallery/screen/scr-09b');
	await entry.waitFor();
	await expect(entry.getByRole('region', { name: 'Everyday FSL · Lesson 2' }).locator('p').first()).toHaveText('Your next step');
});

// SCR-71 (AF-40, audit L993): a class the user teaches says its next work, and a class whose code is on shows that
// code with "Copy code" beside it, offline too (FR-73). The copy is the app's, by the class's place (as on SCR-73).
test('teacher class card on Home: its next work, and its own code with Copy code, offline too', async ({ page, context }) => {
	await page.goto('/gallery/screen/scr-71a');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await page.goto('/gallery/screen/scr-71a');
	const classes = page.locator('[data-entry] li').filter({ has: page.getByRole('button', { name: /Grade/ }) });
	await expect(classes).toHaveCount(2);
	await expect(classes.nth(0).getByRole('button', { name: /Grade 9 FSL Club/ })).toContainText('Alphabet Check 1: opens Dec 8');
	await expect(classes.nth(0)).toContainText('HX7RP3');
	await expect(classes.nth(0).getByRole('button', { name: 'Copy code' })).toBeEnabled();
	// Code off: no code to hand out, so no copy button; the card says "Code off".
	await expect(classes.nth(1).getByRole('button', { name: 'Copy code' })).toHaveCount(0);
	await expect(classes.nth(1)).toContainText('Code off');
});

// SCR-72 (AF-40, audit L1003): the pencil line "Type a name, then tap Create" is gone; the code line is the instruction,
// and offline the line says to connect.
test('create a class: one instruction, the code line, and no pencil line', async ({ page }) => {
	const code = 'We make a 6-character class code for you.';
	for (const [mockup, line] of [['scr-72a', code], ['scr-72b', code], ['scr-72c', 'Connect to the internet, then tap Create.']]) {
		await page.goto(`/gallery/screen/${mockup}`);
		await expect(page.locator('[data-entry] [data-instruction]'), mockup).toHaveText([line]);
	}
});

// CameraStep (UB-15): "Skip for now" sits under the camera frame, never on the camera view (FR-45, NFR-28).
test('camera step: "Skip for now" sits under the frame, never on it', async ({ page }) => {
	for (const width of [320, 1366]) {
		await page.setViewportSize({ width, height: 800 });
		await page.goto('/gallery/ui/CameraFrame');
		await page.locator('[data-entry]').waitFor();
		const steps = page.locator('[data-entry] [data-camera-step]');
		expect(await steps.count(), 'camera steps in the CameraFrame entry').toBeGreaterThan(0);
		for (const step of await steps.all()) {
			const frame = await step.locator('[data-camera]').boundingBox();
			const skip = await step.locator('[data-skip]').boundingBox();
			expect(frame && skip, 'a frame and a skip in every step').toBeTruthy();
			expect(skip!.y, `at ${width} px the skip starts below the frame`).toBeGreaterThanOrEqual(frame!.y + frame!.height);
		}
	}
});

// CameraFrame (S3-11a, F-190): the picture layer is mirrored behind the strip; the words and Mirror view tag are not (FR-50).
test('camera frame: the picture layer is mirrored and the words on top are not (FR-50)', async ({ page }) => {
	await page.goto('/gallery/ui/CameraFrame');
	await page.locator('[data-entry]').waitFor();
	// The live states (LH-6) put plain backdrops in the picture layer too: every layer is mirrored, and the frame with the
	// plain element is the one measured here.
	const transforms = await page.locator('[data-entry] [data-camera-picture]').evaluateAll((els) => els.map((el) => getComputedStyle(el).transform));
	expect(transforms.length, 'picture layers in the CameraFrame entry').toBeGreaterThan(0);
	for (const transform of transforms) expect(transform, 'picture layer is mirrored horizontally').toBe('matrix(-1, 0, 0, 1, 0, 0)');
	const frame = page.locator('[data-entry] [data-camera]').filter({ has: page.locator('[data-plain-picture]') });
	await expect(frame).toHaveCount(1);
	const layer = frame.locator('[data-camera-picture]');
	const state = await frame.getAttribute('data-camera');
	expect(['ready', 'signing']).toContain(state);
	await expect(frame, 'Mirror view tag stays in the frame').toContainText('Mirror view');
	const frameBox = await frame.boundingBox();
	const layerBox = await layer.boundingBox();
	expect(frameBox && layerBox, 'frame and picture layer have layout boxes').toBeTruthy();
	expect(layerBox!.x).toBeGreaterThanOrEqual(frameBox!.x - 1);
	expect(layerBox!.y).toBeGreaterThanOrEqual(frameBox!.y - 1);
	expect(layerBox!.x + layerBox!.width).toBeLessThanOrEqual(frameBox!.x + frameBox!.width + 1);
	expect(layerBox!.y + layerBox!.height).toBeLessThanOrEqual(frameBox!.y + frameBox!.height + 1);
	await expect(frame.locator('.guide'), 'no guide box (owner, 2026-12-11)').toHaveCount(0);
	const stripTransform = await frame.locator('.strip').evaluate((el) => getComputedStyle(el).transform);
	expect(stripTransform, 'strip words are not mirrored').toBe('none');
	const topTransform = await frame.locator('.top').evaluate((el) => getComputedStyle(el).transform);
	expect(topTransform, 'Mirror view and Camera on tags are not mirrored').toBe('none');
	const zOrders = await frame.evaluate((el) => {
		const z = (sel: string) => Number(getComputedStyle(el.querySelector(sel)!).zIndex) || 0;
		return { pic: z('[data-camera-picture]'), top: z('.top'), strip: z('.strip'), bottom: z('.bottom') };
	});
	expect(zOrders.top, 'top tags stack above the picture layer').toBeGreaterThan(zOrders.pic);
	expect(zOrders.bottom, 'the strip row stacks above the picture layer').toBeGreaterThan(zOrders.pic);
	const stripBox = await frame.locator('.strip').boundingBox();
	expect(stripBox, 'the strip has a layout box').toBeTruthy();
	// The gallery cell is narrower than a phone, so two lines of words reach up a little: the centre of the strip is what must stay low.
	expect(stripBox!.y + stripBox!.height / 2, 'the strip sits in the lower half: it does not cover the middle').toBeGreaterThanOrEqual(frameBox!.y + frameBox!.height * 0.5);
	expect(stripBox!.y + stripBox!.height, 'the strip stays inside the frame').toBeLessThanOrEqual(frameBox!.y + frameBox!.height + 1);
	expect(await frame.locator('.strip').evaluate((el) => getComputedStyle(el).backgroundColor), 'the strip is solid').not.toMatch(/rgba|transparent/);
});

// The dark room's message (dark-room-message-1): on a phone, with normal and 200% text, in every language, it leaves the
// middle of the picture free; with normal text the frame keeps its height, so no button below it moves.
test('camera frame dark: the message never covers the middle of the picture, Skip or the tags, also at 200% text', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'reduce' });
	for (const width of [360, 1366])
		for (const lang of LANGS)
			for (const big of width === 360 ? [false, true] : [false]) {
				await page.setViewportSize({ width, height: 800 });
				await page.goto(`/gallery/screen/scr-20l?lang=${lang}`);
				await page.locator('.live-bubble.dark').waitFor();
				if (big) await page.addStyleTag({ content: 'html { font-size: 200% !important }' });
				const where = `${lang} at ${width} px${big ? ', 200% text' : ''}`;
				const at = await page.locator('[data-entry]').evaluate((entry) => {
					const box = (el: Element) => el.getBoundingClientRect().toJSON() as DOMRect;
					const cam = entry.querySelector('[data-camera]')!;
					const [frame, bubble] = [box(cam), box(cam.querySelector('.live-bubble')!)];
					const others = [...cam.querySelectorAll('.top > *, .strip, .tag'), entry.querySelector('[data-skip]')!].map(box).filter((b) => b.width > 0);
					cam.querySelector('.live-layer')!.remove();
					return { frame, bubble, others, without: box(cam).height };
				});
				const middle = at.frame.top + at.frame.height / 2;
				expect(at.bubble.bottom < middle || at.bubble.top > middle, `${where}: the middle is free`).toBe(true);
				expect(at.bubble.top >= at.frame.top && at.bubble.bottom <= at.frame.bottom, `${where}: inside the frame`).toBe(true);
				for (const o of at.others)
					expect(at.bubble.right <= o.left || o.right <= at.bubble.left || at.bubble.bottom <= o.top || o.bottom <= at.bubble.top, `${where}: clear of the tags, the strip and Skip`).toBe(true);
				if (!big) expect(at.frame.height, `${where}: the frame does not grow`).toBeCloseTo(at.without, 0);
			}
});

// Pinned Start and Skip (pinned-start-skip-web; FR-45, NFR-25): the browser's own text size at 200% on a 360 by 800 phone,
// which also changes what a media query's em is (a font size put on html does not). On every camera screen the step's
// button and "Skip for now" are in view at any scroll, nothing ends under them, and the page has room left above them.
const PINNED = ['16', '17a', '17b', '17c', '17d', '18a', '18b', '18c', '18d', '18e', '19', '19b', '20a', '20b', '20l', '21', '22a', '22b', '22c', '22e', '27b', '27c', '30a', '56b', '56d', '56f', '62'];
for (const lang of LANGS)
	test(`camera screens at 200% text: Start and Skip for now stay in view at the bottom (${lang})`, async ({ page }) => {
		test.slow();
		await page.emulateMedia({ reducedMotion: 'reduce' });
		await page.setViewportSize({ width: 360, height: 800 });
		const cdp = await page.context().newCDPSession(page);
		await cdp.send('Page.setFontSizes', { fontSizes: { standard: 32 } });
		for (const id of PINNED) {
			await page.goto(`/gallery/screen/scr-${id}?lang=${lang}`);
			await page.locator('[data-entry] [data-skip]').waitFor();
			await page.evaluate(() => document.fonts.ready);
			const found = await page.locator('[data-entry]').evaluate((entry) => {
				const out: string[] = [];
				const root = document.documentElement;
				if (getComputedStyle(root).fontSize !== '32px') out.push('the text is not at 200%');
				if (root.scrollWidth > innerWidth) out.push('the page scrolls sideways');
				const box = (el: Element) => el.getBoundingClientRect();
				const buttons = [...entry.querySelectorAll('main button')];
				const end = root.scrollHeight - innerHeight;
				for (const top of [0, end / 2, end]) {
					root.scrollTo({ top, behavior: 'instant' });
					for (const el of buttons) {
						const b = box(el);
						const name = `"${el.textContent.trim()}" at scroll ${Math.round(top)}`;
						if (b.top < 0 || b.bottom > innerHeight) out.push(`${name} is out of view (${Math.round(b.top)} to ${Math.round(b.bottom)})`);
						else if (!el.contains(document.elementFromPoint(b.left + b.width / 2, b.top + b.height / 2))) out.push(`${name} is covered`);
						if (b.height < 48) out.push(`${name} is only ${b.height} px high`);
					}
				}
				// At the end of the page every word and picture has come out above the buttons.
				const first = Math.min(...buttons.map((el) => box(el).top));
				for (const el of entry.querySelectorAll('main :is(h2, p, img, [data-instruction], [data-camera], [data-status])')) {
					if (el.closest('button') || el.contains(buttons[0]) || !box(el).height) continue;
					if (box(el).bottom > first) out.push(`under the buttons at the end: ${el.outerHTML.slice(0, 80)}`);
				}
				if (first < innerHeight * 0.5) out.push(`the buttons take ${Math.round(innerHeight - first)} of ${innerHeight} px`);
				// Focus from the top of the page, as Tab does: the browser scrolls the control clear of the buttons.
				for (const el of entry.querySelectorAll<HTMLElement>('button, a[href], summary')) {
					root.scrollTo({ top: buttons.includes(el) ? 0 : end, behavior: 'instant' });
					el.focus();
					const b = box(el);
					if (b.top < 0 || b.bottom > innerHeight || !el.contains(document.elementFromPoint(b.left + b.width / 2, b.top + b.height / 2))) out.push(`focused and hidden: "${el.textContent.trim()}"`);
				}
				return out;
			});
			expect.soft(found, `scr-${id} in ${lang}`).toEqual([]);
		}
	});

// The first download can take a minute or two, so Bao does not say "Almost ready..." beside it; a short load still does.
test('checker loading: Bao says "Almost ready..." only when no file is downloaded for the first time', async ({ page }) => {
	const line = page.locator('[data-entry]').getByText(session['s18a.bubble'].en);
	await page.goto('/gallery/screen/scr-18a');
	await expect(line).toHaveCount(1);
	await page.goto('/gallery/screen/scr-18e');
	await expect(page.locator('[data-entry] [data-mascot]')).toBeVisible();
	await expect(line).toHaveCount(0);
});

// SignCheckReadyScreen (S3-11a, F-190, F-202): hands-seen shows its frame state and line before a try is used (FR-51).
test('camera ready: hands seen draws the hands-seen frame and its line, a plain ready screen does not', async ({ page }) => {
	await page.goto('/gallery/screen/scr-19');
	await expect(page.locator('[data-entry] [data-camera="ready"]')).toHaveCount(1);
	await expect(page.locator('[data-entry]')).not.toContainText('I can see your hands');

	await page.goto('/gallery/screen/scr-19b');
	await expect(page.locator('[data-entry] [data-camera="hands-seen"]')).toHaveCount(1);
	await expect(page.locator('[data-entry]')).toContainText('I can see your hands');
});

// Camera pieces (AF-12, audit L356, L403, L617, L640, L693, L892): every camera-trouble screen stacks "Try again" and
// "Skip for now" at one width; the Mirror view and Camera on tags share one row, in Cebuano too; the signing view has no ring.
test('camera pieces: one width for Skip, one tag row, no ring', async ({ page }) => {
	for (const width of [360, 1366]) {
		await page.setViewportSize({ width, height: 800 });
		for (const id of ['scr-17b', 'scr-18b', 'scr-56d', 'scr-56f']) {
			await page.goto(`/gallery/screen/${id}`);
			const step = page.locator('[data-entry] [data-camera-step]');
			await step.waitFor();
			const skip = await step.locator('[data-skip]').boundingBox();
			const other = await step.locator('button:not([data-skip])').last().boundingBox();
			expect(Math.abs(skip!.width - other!.width), `${id} at ${width} px: Skip as wide as Try again`).toBeLessThan(1);
		}
	}
	await page.setViewportSize({ width: 360, height: 800 });
	await page.goto('/gallery/ui/CameraFrame?lang=ceb');
	const frames = page.locator('[data-entry] [data-camera]:not([data-camera=off]):not([data-camera=getting-ready])');
	await frames.first().waitFor();
	for (const frame of await frames.all()) {
		const tops = await frame.locator('.top > *').evaluateAll((els) => els.map((el) => el.getBoundingClientRect().top));
		expect(tops.length, 'two tags in the top row').toBe(2);
		expect(Math.abs(tops[0] - tops[1]), 'the two tags share one row').toBeLessThan(16);
	}
	await expect(page.locator('[data-entry] .guide'), 'no guide box').toHaveCount(0);
	// The hold ring shows only with a live match (LH-6, F-481); a frame with no live layer draws none.
	await expect(page.locator('[data-entry] [data-camera]:not([data-live]) :is(.ring, .hold-ring, .ring-sample, [data-ring])'), 'no hold ring with no live match').toHaveCount(0);
});

// The live bubble (LH-6, F-484; FR-50): inside the frame, in its own top corner, clear of the tags and the strip, at
// 320 px with normal and 200% text; the ring sits in the strip beside the words, hidden from screen readers.
test('camera frame live: the bubble sits in its corner clear of the tags and the strip, the ring in the strip', async ({ page }) => {
	await page.setViewportSize({ width: 320, height: 800 });
	for (const big of [false, true]) {
		await page.goto('/gallery/ui/CameraFrame');
		await page.locator('[data-entry]').waitFor();
		if (big) await page.addStyleTag({ content: 'html { font-size: 200% !important }' });
		const frames = page.locator('[data-entry] [data-camera]').filter({ has: page.locator('.live-bubble') });
		expect(await frames.count(), 'live frames with a bubble').toBeGreaterThanOrEqual(4);
		const where = big ? '320 px at 200% text' : '320 px';
		for (const frame of await frames.all()) {
			const corner = (await frame.locator('.live-layer').getAttribute('class'))!.includes('right') ? 'right' : 'left';
			const [b, f, others] = await frame.evaluate((el) => {
				const box = (e: Element) => e.getBoundingClientRect().toJSON() as DOMRect;
				return [box(el.querySelector('.live-bubble')!), box(el), [...el.querySelectorAll('.top, .strip, .tag')].map(box)] as const;
			});
			expect(b.left >= f.left - 1 && b.right <= f.right + 1 && b.top >= f.top - 1 && b.bottom <= f.bottom + 1, `${where}: the bubble is inside the frame`).toBe(true);
			for (const o of others) {
				const apart = b.right <= o.left || o.right <= b.left || b.bottom <= o.top || o.bottom <= b.top;
				expect(apart, `${where}: the bubble is clear of the tags and the strip`).toBe(true);
			}
			const gap = corner === 'left' ? b.left - f.left : f.right - b.right;
			expect(gap, `${where}: the ${corner} bubble sits at its own side`).toBeLessThan(f.width / 4);
			expect(b.width, `${where}: the bubble keeps a width cap`).toBeLessThan(f.width);
		}
	}
	// Back at normal text: the ring never makes the strip wrap off the tries tag's line (F-478).
	await page.goto('/gallery/ui/CameraFrame');
	await page.locator('[data-entry]').waitFor();
	const oneRow = (frame: Locator) =>
		frame.evaluate((el) => {
			const [strip, tag] = [el.querySelector('.strip')!, el.querySelector('.bottom .tag')!].map((e) => e.getBoundingClientRect());
			return strip.bottom > tag.top && tag.bottom > strip.top;
		});
	const plain = page.locator('[data-entry] [data-camera="signing"]:not([data-live])');
	await expect(plain, 'one plain signing frame').toHaveCount(1);
	const plainRow = await oneRow(plain);
	const live = page.locator('[data-entry] [data-camera][data-live]');
	for (const frame of await live.all()) {
		expect(await oneRow(frame), '320 px: the ring keeps the strip on the line of the plain signing frame').toBe(plainRow);
		const slot = frame.locator('.strip [data-ring]');
		await expect(slot, 'the ring sits in the strip').toHaveCount(1);
		await expect(slot, 'the ring is hidden from screen readers').toHaveAttribute('aria-hidden', 'true');
		await expect(frame.getByRole('status'), 'one polite status region per frame').toHaveCount(1);
	}
});

// Camera trouble (AF-29, audit L614, L623, L895): the website shows only its own fix for a blocked camera, never the
// phone steps; in an exam "Skip for now" is the main button, as the clock runs; while the checker loads, one line says
// the frames stay on this device (FR-42).
test('camera trouble: the website fix only, Skip first in an exam, the device line while loading', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	for (const id of ['scr-17a', 'scr-56d']) {
		await page.goto(`/gallery/screen/${id}`);
		await entry.locator('[data-camera-step]').waitFor();
		await expect.soft(entry.getByText('On the website: tap the camera icon in the address bar.'), `${id}: the website fix`).toBeVisible();
		await expect.soft(entry.getByText(/phone's Settings|Tap Camera, then Allow/), `${id}: no phone steps`).toHaveCount(0);
	}
	await expect.soft(entry.locator('[data-skip]'), 'scr-56d: Skip is the main button').toHaveClass(/\bmain\b/);
	await expect.soft(entry.getByRole('button', { name: 'Try again' }), 'scr-56d: Try again is the second button').toHaveClass(/\bsecond\b/);
	await page.goto('/gallery/screen/scr-18a');
	await expect.soft(entry.getByText('Stays on this device'), 'scr-18a: the device line').toBeVisible();
});

const CAMERA_TEXT = { ...common, ...session } as Record<string, { en: string }>;
const sayCamera = (key: string, slots: Record<string, string | number> = {}) =>
	CAMERA_TEXT[key].en.replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));

test("camera signing: each can't-see reason shows its own line and uses no try", async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const cases = [
		['scr-20b', 's20b.alert.nohand'],
		['scr-20c', 's20b.alert.partlyout'],
		['scr-20d', 's20b.alert.toodark'],
		['scr-20e', 's20b.alert.toofar']
	] as const;
	const seen = new Set<string>();
	for (const [id, key] of cases) {
		await page.goto(`/gallery/screen/${id}`);
		const cam = entry.locator('[data-camera="no-hands"]');
		await expect(cam, `${id}: no-hands camera frame`).toHaveCount(1);
		const line = sayCamera(key);
		seen.add(line);
		await expect(cam.getByText(line, { exact: true }), `${id}: reason text`).toBeVisible();
		await expect(cam.locator('.tag', { hasText: sayCamera('cam.notry') }), `${id}: no try used tag`).toHaveCount(1);
	}
	expect(seen.size, 'four distinct can\'t-see texts').toBe(4);
});

test('camera signing: with the camera off the tag reads Camera off and no hold ring is drawn', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-20f');
	const cam = entry.locator('[data-camera="off"]');
	await expect(cam, 'scr-20f: off camera frame').toHaveCount(1);
	await expect(cam.getByText(sayCamera('cam.off'), { exact: true }), 'scr-20f: Camera off tag').toBeVisible();
	await expect(entry.locator('.ring'), 'scr-20f: no hold ring').toHaveCount(0);
});

test('camera signing: a moving sign is told to keep going, never to hold (SC-MOVE-1)', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	for (const id of ['scr-20p', 'scr-20q']) {
		await page.goto(`/gallery/screen/${id}`);
		await expect(entry.getByText(sayCamera('s20.live.move'), { exact: true }), `${id}: the words`).toBeVisible();
		await expect(entry.locator('[role="status"]').filter({ hasText: sayCamera('s20.live.saymove') }), `${id}: said once`).toHaveCount(1);
		await expect(entry.getByText(sayCamera('s20.live.hold')), `${id}: no hold`).toHaveCount(0);
	}
});

test('camera missed: each hint shows its own line', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const cases = [
		['scr-22a', 's22.hint.slower'],
		['scr-22c', 's22.hint.light'],
		['scr-22d', 's22.hint.distance'],
		['scr-22f', 's22.hint.move']
	] as const;
	for (const [id, key] of cases) {
		await page.goto(`/gallery/screen/${id}`);
		const note = entry.locator('.note', { hasText: sayCamera('s22.hint.label') });
		await expect(note, `${id}: hint note`).toBeVisible();
		await expect(note.getByText(sayCamera(key)), `${id}: hint text`).toBeVisible();
		await expect(entry.getByText(sayCamera('s22.miss', { sign: sayCamera('letter.a') }), { exact: true }), `${id}: miss line`).toBeVisible();
	}
});

test('camera missed: after the sixth miss only Skip is drawn', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-22e');
	await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true }), 'scr-22e: Skip button').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true }), 'scr-22e: no Try again button').toHaveCount(0);
	const tags = entry.locator('[data-camera] .tag');
	await expect(tags, 'scr-22e: only Mirror view tag').toHaveCount(1);
	await expect(tags.first(), 'scr-22e: Mirror view tag text').toHaveText(sayCamera('cam.mirror'));
	await expect(entry.getByText(sayCamera('cam.skiponly'), { exact: true }), 'scr-22e: skip-only instruction').toBeVisible();
});

test('camera problem: in use, blocked and the phone line each show their own words', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-17c');
	await expect(entry.getByRole('heading', { name: sayCamera('s17c.title'), exact: true }), 'scr-17c: in-use title').toBeVisible();
	await expect(entry.getByText(sayCamera('s17b.msg.inuse'), { exact: true }), 'scr-17c: in-use message').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true }), 'scr-17c: Try again button').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true }), 'scr-17c: Skip button').toBeVisible();

	await page.goto('/gallery/screen/scr-17d');
	await expect(entry.getByText(sayCamera('s17b.msg.blocked'), { exact: true }), 'scr-17d: blocked message').toBeVisible();
	await expect(entry.getByText(sayCamera('cam.skiponly'), { exact: true }), 'scr-17d: skip-only instruction').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true }), 'scr-17d: Skip button').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true }), 'scr-17d: no Try again button').toHaveCount(0);

	await page.goto('/gallery/screen/scr-17e');
	await expect(entry.getByText(sayCamera('s17b.msg.phone'), { exact: true }), 'scr-17e: phone message').toBeVisible();
	await expect(entry.getByText(sayCamera('s17b.msg'), { exact: true }), 'scr-17e: no webcam message').toHaveCount(0);

	await page.goto('/gallery/screen/scr-17b');
	await expect(entry.getByText(sayCamera('s17b.msg'), { exact: true }), 'scr-17b: webcam message').toBeVisible();
	await expect(entry.getByText(sayCamera('s17b.msg.phone'), { exact: true }), 'scr-17b: no phone message').toHaveCount(0);
});

test.describe('camera problem on a phone', () => {
	test.use({ isMobile: true, hasTouch: true, viewport: { width: 390, height: 780 } });
	test('camera problem: a refused camera on a phone names its settings, with Try again and Skip', async ({ page }) => {
		const entry = page.locator('[data-entry]');
		await page.goto('/gallery/screen/scr-17a');
		await expect(entry.getByText(sayCamera('s17b.msg.blocked'), { exact: true })).toBeVisible();
		await expect(entry.getByText(sayCamera('s17.web'), { exact: true })).toHaveCount(0);
		await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true })).toBeVisible();
		await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true })).toBeVisible();
	});
});

test('camera loading: load, too-old and stopped each show their own line, and too-old has Skip and no Try again', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-18b');
	await expect(entry.getByText(sayCamera('s18b.failed.load'), { exact: true }), 'scr-18b: load failure line').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true }), 'scr-18b: Try again button').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true }), 'scr-18b: Skip button').toBeVisible();

	await page.goto('/gallery/screen/scr-18c');
	await expect(entry.getByText(sayCamera('s18b.failed.tooold'), { exact: true }), 'scr-18c: too-old failure line').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true }), 'scr-18c: Skip button').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true }), 'scr-18c: no Try again button').toHaveCount(0);
	await expect(entry.getByText(sayCamera('cam.skiponly'), { exact: true }), 'scr-18c: skip-only instruction').toBeVisible();

	await page.goto('/gallery/screen/scr-18d');
	await expect(entry.getByText(sayCamera('s18b.failed.stopped'), { exact: true }), 'scr-18d: stopped failure line').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.tryagain'), exact: true }), 'scr-18d: Try again button').toBeVisible();
	await expect(entry.getByRole('button', { name: sayCamera('btn.skip'), exact: true }), 'scr-18d: Skip button').toBeVisible();
});

// Quiz options and Match (AF-13, audit L366 to L369, L379, L380; AF-28b, L569): a miss has a dashed edge and right a solid one, so the
// two differ in grey; a status line never changes a row's height or moves its words; the Match tile is big, the board capped.
test('quiz option and match: a dashed miss, steady rows, a big tile, a capped board', async ({ page }) => {
	const heights = (rows: Locator) => rows.evaluateAll((els) => els.map((el) => Math.round(el.getBoundingClientRect().height)));
	const wordTops = (board: Locator) =>
		board.locator('.words').evaluateAll((els) => els.map((el) => Math.round(el.getBoundingClientRect().top - el.closest('.option')!.getBoundingClientRect().top)));
	for (const [width, lang] of [[360, 'en'], [360, 'fil'], [360, 'ceb'], [320, 'fil'], [1366, 'en']] as const) {
		await page.setViewportSize({ width, height: 800 });
		await page.goto(`/gallery/ui/QuizOption?lang=${lang}`);
		const options = page.locator('[data-entry] .option:not(.solo)');
		await options.first().waitFor();
		expect(new Set(await heights(options)).size, `${lang} at ${width} px: every option is one height`).toBe(1);
		// AF-28b (audit L569): a letter answer keeps one height too, and its letter sits centred and big.
		const letters = page.locator('[data-entry] .option.solo');
		await expect(letters, 'A, NG and Ñ (as N and a tilde) are all letter answers').toHaveCount(3);
		expect(new Set(await heights(letters)).size, `${lang} at ${width} px: every letter answer is one height`).toBe(1);
		const looks = await letters.locator('.words').evaluateAll((els) =>
			els.map((el) => {
				const range = document.createRange();
				range.selectNodeContents(el);
				const text = range.getBoundingClientRect();
				const box = el.closest('.option')!.getBoundingClientRect();
				return [Math.abs(text.left + text.right - box.left - box.right) / 2, parseFloat(getComputedStyle(el).fontSize)];
			})
		);
		for (const [off, size] of looks) {
			expect(off, `${lang} at ${width} px: the letter sits in the middle of its box`).toBeLessThanOrEqual(2);
			expect(size, `${lang} at ${width} px: the letter is at least 28 px (it was 20)`).toBeGreaterThanOrEqual(28);
		}
		const edge = (status: string) => page.locator(`[data-entry] .option:not(.solo)[data-status=${status}]`).evaluate((el) => getComputedStyle(el).borderTopStyle);
		expect([await edge('right'), await edge('miss')], 'right solid, miss dashed').toEqual(['solid', 'dashed']);
		await page.goto(`/gallery/ui/MatchBoard?lang=${lang}`);
		const rest = page.locator('[data-entry] .match').first();
		const marked = page.locator('[data-entry] .match').last();
		await rest.waitFor();
		expect(await heights(marked.locator('.option')), `${lang} at ${width} px: marks keep the Match rows' height`).toEqual(await heights(rest.locator('.option')));
		expect(await wordTops(marked), `${lang} at ${width} px: the letters stay put`).toEqual(await wordTops(rest));
		const tile = (await rest.locator('.signer').first().boundingBox())!;
		expect(tile.width, 'the Match tile is at least 112 px wide (it was 80)').toBeGreaterThanOrEqual(112);
		expect((await rest.boundingBox())!.width, 'the Match board is at most 40rem wide').toBeLessThanOrEqual(640);
	}
});

// SCR-42a (AF-27): the download shows a real progress bar that sits at the count its words give (NFR-26).
test('install: the progress bar sits at the count its words give', async ({ page }) => {
	await page.goto('/gallery/screen/scr-42a');
	const bar = page.locator('[data-entry] progress');
	await expect(bar).toHaveCount(1);
	await expect(bar).toHaveAttribute('value', '2');
	await expect(bar).toHaveAttribute('max', '4');
	await expect(bar).toHaveAccessibleName('Getting lessons ready for offline: 2 of 4 courses');
});

// SCR-38 and SCR-39 (AF-33, OS-15): the "Privacy notice" row opens the notice (SCR-03, which names RA 10173) for a
// guest and for an account, with the network off (FR-14, NFR-01). A signed-in user gets the read-only notice with only
// Back (AF-33b); the guest (scr-38b) gets the sign-up version.
test('privacy: the Privacy notice row opens the notice from Settings and Account, offline too', async ({ page, context }) => {
	await page.goto('/gallery/screen/scr-38a');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	for (const [mockup, notice] of [['scr-38a', 'scr-03-read'], ['scr-70', 'scr-03-read'], ['scr-38b', 'scr-03'], ['scr-39a', 'scr-03-read'], ['scr-39e', 'scr-03-read']]) {
		await page.goto(`/gallery/screen/${mockup}`);
		await page.locator('[data-entry]').getByRole('button', { name: /^Privacy notice/ }).click();
		await expect(page, `${mockup}: the row opens ${notice}`).toHaveURL(new RegExp(`/gallery/screen/${notice}([?]|$)`));
		const entry = page.locator('[data-entry]');
		await expect(entry.getByText('(RA 10173)'), `${mockup}: the notice names RA 10173`).toBeVisible();
		const signUp = entry.getByRole('button', { name: 'I agree, sign up with Google' });
		await expect(signUp, `${mockup}: sign-up button only for the guest`).toHaveCount(notice === 'scr-03' ? 1 : 0);
		if (notice === 'scr-03-read') {
			// The top bar's arrow and the bar's Back button are the only buttons.
			await expect(entry.getByRole('button'), `${mockup}: only Back`).toHaveCount(2);
			await expect(entry.getByRole('button', { name: 'Back', exact: true }), `${mockup}: both are Back`).toHaveCount(2);
		}
	}
});

// Bao's speech bubble (AF-18, audit L152, L193, L228, L764, L770): its tail points at Bao: from the side when the bubble
// sits beside him, up under his middle when it wraps below him, down above the lesson island. The empty-state bubble
// shows no second Bao face beside the line.
const bubbles = (page: Page) =>
	page.locator('[data-entry] [data-mascot]:has(.bubble)').evaluateAll((els) =>
		els.map((el) => {
			const bubble = el.querySelector('.bubble')!;
			const tail = getComputedStyle(bubble, '::before');
			const b = bubble.getBoundingClientRect();
			const bao = el.querySelector('.body, .scene')!.getBoundingClientRect();
			const tip = b.left + bubble.clientLeft + parseFloat(tail.left) + parseFloat(tail.width) / 2;
			const level = b.top + bubble.clientTop + parseFloat(tail.top) + parseFloat(tail.height) / 2;
			return {
				crossing: el.classList.contains('crossing'),
				tail: tail.content !== 'none' && tail.display !== 'none',
				side: parseFloat(tail.left) < 0 && b.left >= bao.right - 1 && level >= bao.top + bao.height / 4 && level <= bao.bottom,
				up: parseFloat(tail.top) < 0 && b.top >= bao.bottom - 1 && Math.abs(tip - (bao.left + bao.right) / 2) <= 4,
				down: parseFloat(tail.bottom) < 0 && bao.top >= b.bottom - 1,
				faces: bubble.querySelectorAll('img').length
			};
		})
	);
test('mascot: the bubble points at Bao, and the empty-state bubble has no second face', async ({ page }) => {
	// Bao's still: Hello's tilt turns his drawn box while the bubble stays where it is.
	await page.emulateMedia({ reducedMotion: 'reduce' });
	for (const width of [360, 1366]) {
		await page.setViewportSize({ width, height: 800 });
		for (const path of ['ui/Mascot', 'ui/AppFrame', 'ui/EmptyState', 'screen/scr-35b', 'screen/scr-36b']) {
			await page.goto(`/gallery/${path}`);
			await page.locator('[data-entry] [data-mascot]').first().waitFor();
			const found = await bubbles(page);
			expect(found.length, `${path}: bubbles`).toBeGreaterThan(0);
			for (const [i, m] of found.entries()) {
				const where = `${path} at ${width} px, bubble ${i + 1}`;
				expect.soft(m.tail, `${where}: has a tail`).toBe(true);
				if (m.crossing) expect.soft(m.down, `${where}: the tail points down at the island`).toBe(true);
				else expect.soft(m.side || m.up, `${where}: the tail points at Bao, from the side or from under him`).toBe(true);
				if (path !== 'ui/Mascot' && path !== 'ui/AppFrame') expect.soft(m.faces, `${where}: no second face in the bubble`).toBe(0);
			}
		}
	}
});

// SCR-39a (AF-33, audit L783): on a laptop, Delete has its own row under Log out, never level with it.
test('account: Delete sits in its own row, below Log out, at 1366 px', async ({ page }) => {
	await page.setViewportSize({ width: 1366, height: 900 });
	await page.goto('/gallery/screen/scr-39a');
	const entry = page.locator('[data-entry]');
	const logOut = (await entry.getByRole('button', { name: 'Log out', exact: true }).boundingBox())!;
	const remove = (await entry.getByRole('button', { name: 'Delete my account', exact: true }).boundingBox())!;
	expect(remove.y, 'Delete starts below the bottom of Log out').toBeGreaterThan(logOut.y + logOut.height);
});

// CourseCard (AF-23, audit L299, L302, L305, L306): each course island has its own icon, so the courses differ in grey;
// the loading card's band is the darker block colour; pressed differs from rest; the cards of one row are one height;
// the course bar is ProgressBar's 12 px bar.
test('course card: one icon per course, a visible loading band, a pressed look, one height per row', async ({ page }) => {
	await page.setViewportSize({ width: 1366, height: 900 });
	await page.goto('/gallery/ui/CourseCard');
	const cards = page.locator('[data-entry] .card');
	await cards.first().waitFor();
	const icons = await Promise.all([1, 2, 3, 4].map((n) => page.locator(`[data-entry] .card.island-${n}:not([aria-disabled]) .art .icon`).first().innerHTML()));
	expect.soft(new Set(icons).size, 'four course islands, four different icons').toBe(4);
	const band = await page.locator('[data-entry] .card.loading .art').evaluate((el) => getComputedStyle(el).backgroundColor);
	const edge = await page.evaluate(() => {
		const probe = document.createElement('i');
		probe.style.color = 'var(--c-locked-edge)';
		document.body.append(probe);
		return getComputedStyle(probe).color;
	});
	expect.soft(band, "the loading band is the loading blocks' colour").toBe(edge);
	const look = (sel: string) =>
		page.locator(`[data-entry] .card${sel}`).first().evaluate((el) => {
			const s = getComputedStyle(el);
			return `${s.borderTopColor} ${s.backgroundColor}`;
		});
	expect.soft(await look('.is-pressed'), 'pressed differs from rest by colour').not.toBe(await look(':not([class*=is-])'));
	// Rows by the cell's top: a hover or pressed card is moved by its press depth.
	const boxes = await cards.evaluateAll((els) => els.map((el) => [Math.round(el.closest('.cell')!.getBoundingClientRect().top), Math.round(el.getBoundingClientRect().height)]));
	const rows = new Map<number, Set<number>>();
	for (const [top, height] of boxes) rows.set(top, (rows.get(top) ?? new Set()).add(height));
	expect.soft(rows.size, 'the cards sit in rows').toBeGreaterThan(1);
	for (const [top, heights] of rows) expect.soft([...heights], `the row at ${top} px: one height`).toHaveLength(1);
	const bar = await page.locator('[data-entry] .card progress').evaluate((el) => [el.getBoundingClientRect().height, getComputedStyle(el).appearance]);
	expect.soft(bar, "ProgressBar's bar: 12 px, drawn by hand").toEqual([12, 'none']);
});

// Challenge and Final Quest screens (AF-31, audit L716, L719, L721, L723): "Not completed yet" is said once, and at half
// or less Bao says the softer line; no Tip row until the FSL reviewer's words exist; "Sign up with Google" on one line.
test('U5 screens: said once, a softer line at half, no placeholder tip, Sign up on one line', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 800 });
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-28c');
	await entry.locator('h2').waitFor();
	const words = await entry.innerText();
	expect.soft(words.split('Not completed yet').length - 1, 'scr-28c: "Not completed yet" once').toBe(1);
	await expect.soft(entry.locator('[data-mascot] .bubble'), 'scr-28c at 3 of 6: the softer line').toHaveText("Nice try. Let's go again.");
	await page.goto('/gallery/screen/scr-30b');
	await entry.locator('h2').waitFor();
	await expect.soft(entry, "scr-30b: no Tip row with the FSL reviewer's placeholder").not.toContainText(/Tip|FSL reviewer/);
	await page.setViewportSize({ width: 1366, height: 900 });
	for (const lang of ['en', 'fil', 'ceb']) {
		await page.goto(`/gallery/screen/scr-29b?lang=${lang}`);
		const buttons = entry.locator('.actions button');
		await buttons.first().waitFor();
		const heights = await buttons.evaluateAll((els) => els.map((el) => Math.round(el.getBoundingClientRect().height)));
		expect.soft(heights, `scr-29b in ${lang} at 1366 px: Start and Sign up, each on one line`).toEqual([heights[0], heights[0]]);
	}
});

// The Sign Check results (AF-30, audit L106, L643, L646, L655, L673, L679, L685; AF-31 and AF-28 hand-offs): the pass
// ties the result to the asked sign and says it once; "can't see your hands" says the fix once; while signing a line
// says the frames stay on this device; no placeholder tip and no repeated bubble on a miss; Mastered says what it
// means; a lesson number and "Sign Check" never break apart; the badge hint is 14 px or more and the badge centred.
test('U4b-2 screens: the matched sign, said once, the device line, Mastered explained, no stranded number', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 800 });
	const entry = page.locator('[data-entry]');
	const open = (id: string, lang = 'en') => page.goto(`/gallery/screen/${id}?lang=${lang}`).then(() => entry.locator('h1, h2, [data-camera-step]').first().waitFor());
	await open('scr-21');
	await expect.soft(entry, 'scr-21: the sign matched').toContainText('Your sign matched A.');
	await expect.soft(entry, 'scr-21: "Sign Check passed" is not repeated').not.toContainText('Sign Check passed');
	await open('scr-21', 'ceb');
	expect.soft(await entry.textContent(), 'scr-21 in ceb: the sign is joined to its word').toContain('sa\u00a0A.');
	for (const id of ['scr-20a', 'scr-20b']) {
		await open(id);
		await expect.soft(entry.getByText('Stays on this device'), `${id}: the device line`).toBeVisible();
	}
	expect.soft((await entry.innerText()).split('Move into').length - 1, 'scr-20b: the fix is said once').toBe(1);
	await open('scr-22a');
	await expect.soft(entry, "scr-22a: no Tip row with the FSL reviewer's placeholder").not.toContainText(/Tip|FSL reviewer/);
	await open('scr-22b');
	await expect.soft(entry.locator('[data-mascot] .bubble'), 'scr-22b: the bubble does not repeat the instruction').not.toContainText('Watch closely');
	await open('scr-24a');
	await expect.soft(entry, 'scr-24a: what Mastered means').toContainText(/Mastered: you passed Sign\sCheck/);
	for (const lang of ['en', 'fil', 'ceb']) {
		await open('scr-24b', lang);
		expect.soft(await entry.locator('h2').textContent(), `scr-24b in ${lang}: the lesson number is joined to its word`).toMatch(/\u00a01\b/);
		await open('scr-25', lang);
		expect.soft(await entry.locator('.badge .rule').textContent(), `scr-25 in ${lang}: "Sign Check" never breaks`).toContain('Sign\u00a0Check');
		const size = await entry.locator('.badge .rule').evaluate((el) => parseFloat(getComputedStyle(el).fontSize));
		expect.soft(size, `scr-25 in ${lang}: the badge hint is 14 px or more`).toBeGreaterThanOrEqual(14);
	}
	await page.setViewportSize({ width: 1366, height: 800 });
	await open('scr-25');
	const [medal, dialog] = await Promise.all([entry.locator('.badge .medal').boundingBox(), entry.locator('dialog').boundingBox()]);
	expect.soft(Math.abs(medal!.x + medal!.width / 2 - (dialog!.x + dialog!.width / 2)), 'scr-25 at 1366 px: the badge is centred').toBeLessThan(2);
});

// SCR-59 (AF-39, audit L946): only the student's own row says how far the next place is; the last row is never marked;
// on a laptop the rows are capped, so a name and its points stay close.
test('leaderboard: the next place on your own row only, never a mark on the last row, capped rows', async ({ page }) => {
	await page.setViewportSize({ width: 1366, height: 900 });
	for (const [mockup, line] of [['scr-59a', '30 points to reach number 2'], ['scr-59c', '15 points to reach number 11']]) {
		await page.goto(`/gallery/screen/${mockup}`);
		const rows = page.locator('[data-entry] ol > li');
		await expect(page.locator('[data-entry]').getByText(/points to reach/), mockup).toHaveCount(1);
		await expect(rows.filter({ hasText: /points to reach/ }), mockup).toHaveAttribute('aria-current', 'true');
		await expect(rows.filter({ hasText: /points to reach/ }), mockup).toContainText(line);
		await expect(rows.last(), mockup).not.toContainText(/points to reach|last/i);
		expect((await page.locator('[data-entry] ol').boundingBox())!.width, mockup).toBeLessThanOrEqual(640);
	}
});

// SCR-61 (AF-39, audit L968): "Needs you" comes first, and at 360 by 640 the bottom tabs never cover its Redo button;
// with no redo allowed there is no Redo button and no redo line.
test('my results: Redo in view above the tabs at 360 by 640, no redo line when none is allowed', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 640 });
	await page.goto('/gallery/screen/scr-61a');
	const redo = page.locator('[data-entry]').getByRole('button', { name: 'Redo item' });
	await expect(redo).toHaveCount(1);
	await expect(redo).toBeInViewport({ ratio: 1 });
	const hit = await redo.evaluate((b) => {
		const r = b.getBoundingClientRect();
		const top = document.elementFromPoint(r.left + r.width / 2, r.bottom - 2);
		return !!top && b.contains(top);
	});
	expect(hit, 'nothing covers the Redo button').toBe(true);
	await page.goto('/gallery/screen/scr-61c');
	await expect(page.locator('[data-entry]').getByRole('button', { name: 'Redo item' })).toHaveCount(0);
	await expect(page.locator('[data-entry] [data-instruction]')).toHaveText(['Tap Class work to do more class work.']);
});

// SCR-63 (AF-39, audit L982): the "erased within 30 days" line is at least 14 px.
test('leave a class: the erase line is at least 14 px', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 800 });
	await page.goto('/gallery/screen/scr-63a');
	const size = await page.getByText('Our server erases your class results within 30 days.').evaluate((e) => parseFloat(getComputedStyle(e).fontSize));
	expect(size).toBeGreaterThanOrEqual(14);
});

// Lesson and quiz screens (AF-28, audit L564, L578, L586): Next shows only once every Match pair is settled; offline,
// "Try again" sits inside the video box and not in the button row; under 60% the quiz result leads with "Almost
// there" and still offers no way to Sign Check (FR-30).
test('U4a screens: Next after the last pair, Try again in the video box, Almost there with Sign Check still shut', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-14');
	await entry.locator('[data-instruction]').first().waitFor();
	await expect.soft(entry.getByRole('button', { name: 'Next' }), 'scr-14 mid-game: no Next').toHaveCount(0);
	await page.goto('/gallery/screen/scr-14-settled');
	await entry.getByRole('button', { name: 'Next' }).click();
	await expect.soft(page, 'scr-14-settled: Next leads to the quiz result').toHaveURL(/\/gallery\/screen\/scr-15b(\?|$)/);
	await page.goto('/gallery/screen/scr-12d');
	await expect.soft(entry.locator('[data-status="missing"]').getByRole('button', { name: 'Try again' }), 'scr-12d: Try again in the video box').toHaveCount(1);
	await expect.soft(entry.getByRole('button', { name: 'Try again' }), 'scr-12d: one Try again only').toHaveCount(1);
	await page.goto('/gallery/screen/scr-15a');
	await expect.soft(entry.locator('h2'), 'scr-15a: the heading leads with Almost there').toHaveText('Almost there');
	await expect.soft(entry.getByText('2 of 5 right'), 'scr-15a: the score still shows').toBeVisible();
	await expect.soft(entry.getByRole('button', { name: /Sign Check/ }), 'scr-15a: no way to Sign Check under 60%').toHaveCount(0);
});

// SCR-57 (AF-37b, audit L913, owner step 7 A): each missed or skipped camera item is named in its own row with its
// own quiet "Report a camera miss" (s57.flag), which opens the flag sheet (SCR-60); no flag label wraps at 1366; the answers stay
// locked until the close time (FR-102). The not-counted line shows on a time-up only (FR-98, owner item 9).
test('exam handed in: one named flag per camera item, the not-counted line only on a time-up', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const flagName = classes['s57.flag'].en;
	const flags = entry.getByRole('button', { name: flagName });
	await page.setViewportSize({ width: 1366, height: 900 });
	for (const [mockup, items, timeUp] of [['scr-57a', ['4', '5', '8'], false], ['scr-57b', [], true], ['scr-57c', ['4'], true]] as const) {
		const n = items.length;
		await page.goto(`/gallery/screen/${mockup}`);
		await entry.locator('[data-instruction]').waitFor();
		await expect.soft(flags, `${mockup}: ${n} flags`).toHaveCount(n);
		const rows = await entry.locator('li').filter({ has: page.getByRole('button', { name: flagName }) }).allTextContents();
		expect.soft(rows.map((r) => r.match(/Item\W+(\d+)\W+Sign Check/)?.[1]), `${mockup}: each flag in its own item's row`).toEqual(items);
		// The lines each flag's words take, its icon left out.
		const lines = await flags.evaluateAll((els) =>
			els.map((b) => {
				const tops = new Set<number>();
				const walk = document.createTreeWalker(b, NodeFilter.SHOW_TEXT);
				for (let node = walk.nextNode(); node; node = walk.nextNode()) {
					if (!node.textContent?.trim()) continue;
					const range = document.createRange();
					range.selectNodeContents(node);
					for (const r of range.getClientRects()) tops.add(Math.round(r.top));
				}
				return tops.size;
			})
		);
		expect.soft(lines, `${mockup}: no flag label wraps at 1366`).toEqual(Array(n).fill(1));
		await expect.soft(entry.getByText(/^Your answers open on/), `${mockup}: the answers stay locked`).toBeVisible();
		await expect.soft(entry.getByText('The item you were on was not counted.'), `${mockup}: the not-counted line`).toHaveCount(timeUp ? 1 : 0);
	}
	await page.goto('/gallery/screen/scr-57a');
	await flags.nth(2).click();
	await expect(page, 'a flag opens the flag sheet').toHaveURL(/\/gallery\/screen\/scr-60a(\?|$)/);
});

// SCR-56 (AF-38, audit L883, L886, L898, L901, L904; OS-21, OS-22): every exam item has one steady "Hand in now" in the
// top bar, which opens the confirm (SCR-56h); the last minute is said in words, the numbers kept, with no line before
// the question; a not-passed result has no "Camera off" chip; a tapped answer shows as chosen, with Next.
test('exam items: one steady Hand in, the last minute in words, a chosen answer', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const handIn = entry.getByRole('button', { name: 'Hand in now' });
	const lastLine = entry.getByText('When the time ends, your answers are handed in.');
	// The gallery draws an entry after the page loads: wait for it, or a check for "none" passes on an empty page.
	const open = async (mockup: string) => {
		await page.goto(`/gallery/screen/${mockup}`);
		await entry.locator('[data-instruction]').first().waitFor();
	};
	for (const width of [360, 1366]) {
		await page.setViewportSize({ width, height: 800 });
		for (const id of ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'i']) {
			await open(`scr-56${id}`);
			await expect.soft(handIn, `scr-56${id} at ${width}: one Hand in now`).toHaveCount(1);
			await expect.soft(handIn, `scr-56${id} at ${width}: Hand in now in view`).toBeInViewport();
			await expect.soft(entry.locator('.chip:is([data-status="time-left"], [data-status="last-minute"])'), `scr-56${id}: the timer in view`).toBeInViewport();
		}
	}
	await open('scr-56a');
	await expect.soft(entry.locator('[data-status="time-left"]'), 'scr-56a: the usual words').toHaveText('12:40 left');
	await expect.soft(lastLine, 'scr-56a: no last-minute line').toHaveCount(0);
	await open('scr-56g');
	await expect.soft(entry.locator('[data-status="last-minute"]'), 'scr-56g: the last minute in words, the numbers kept').toHaveText('Last minute: 0:58');
	await expect.soft(lastLine, 'scr-56g: the line that stays').toBeVisible();
	await expect.soft(entry.locator('[data-status="resumed"]:not(.chip), [data-status="offline"]:not(.chip)'), 'scr-56g: no line before the question').toHaveCount(0);
	await open('scr-56c');
	await expect.soft(entry.locator('[data-status="camera-off"]'), 'scr-56c: no Camera off chip on a result').toHaveCount(0);
	await open('scr-56i');
	await expect.soft(entry.locator('button[aria-pressed="true"]'), 'scr-56i: one answer chosen').toHaveText(/^\s*B\s*Chosen\s*$/);
	await expect.soft(entry.getByRole('button', { name: 'Next' }), 'scr-56i: Next goes on').toBeVisible();
	await open('scr-56a');
	await handIn.click();
	await expect(page, 'Hand in now opens the confirm').toHaveURL(/\/gallery\/screen\/scr-56h(\?|$)/);
	await expect(page.getByRole('dialog')).toContainText('Not answered: 3 of 10 items.');
});

// SCR-62 (AF-37b, audit L932, owner item 9): before Start, the redo says the better of the two results stays (FR-100).
test('redo: the keep-the-better line is in view above Start', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 800 });
	await page.goto('/gallery/screen/scr-62');
	const line = page.locator('[data-entry]').getByText('If the redo does not pass, you keep the better of your two results.');
	await expect(line).toBeInViewport({ ratio: 1 });
	const start = page.locator('[data-entry]').getByRole('button', { name: 'Start' });
	expect((await line.boundingBox())!.y).toBeLessThan((await start.boundingBox())!.y);
});

// SCR-73 (AF-41, audit L1008, L1011, L1014): the ways to add work come before the work: at 360 by 800 "New lesson" is on
// the first screen, above the bottom tabs, and at 1366 all four sit beside the code card. The work is a table with a count bar and the due
// marks, the class tab says "Class settings", and offline the four are off, keep their words, and one line says why.
test('teacher class page: the four actions before the work and beside the code; the work as a table', async ({ page }) => {
	const actions = ['New lesson', 'Assign a public lesson', 'New exam', 'Export grades'];
	const entry = page.locator('[data-entry]');
	await page.setViewportSize({ width: 360, height: 800 });
	await page.goto('/gallery/screen/scr-73b');
	const first = entry.getByRole('button', { name: 'New lesson' });
	await expect(first).toBeInViewport({ ratio: 1 });
	const hit = await first.evaluate((b) => {
		const r = b.getBoundingClientRect();
		const top = document.elementFromPoint(r.left + r.width / 2, r.bottom - 2);
		return !!top && b.contains(top);
	});
	expect(hit, 'the bottom tabs do not cover New lesson').toBe(true);
	const table = entry.getByRole('table');
	const tableTop = (await table.boundingBox())!.y;
	for (const name of actions) expect((await entry.getByRole('button', { name }).boundingBox())!.y, name).toBeLessThan(tableTop);
	await page.setViewportSize({ width: 1366, height: 800 });
	const code = (await entry.getByRole('region', { name: 'Class code' }).boundingBox())!;
	for (const name of actions) {
		const box = (await entry.getByRole('button', { name }).boundingBox())!;
		expect(box.x, `${name} beside the code card`).toBeGreaterThanOrEqual(code.x + code.width);
		expect(box.y, `${name} beside the code card`).toBeLessThan(code.y + code.height);
	}
	await expect(table.locator('thead th')).toHaveText(['Title', 'Type', 'Date', 'Status', 'Progress', 'Options']);
	await expect(table.locator('progress')).toHaveCount(2);
	await expect(table.getByText('3 of 5 students done')).toBeVisible();
	await expect(table.locator('[data-status="overdue"]')).toHaveText('Overdue');
	await expect(table.locator('[data-status="due-soon"]')).toHaveText('Due soon');
	await expect(entry.getByRole('button', { name: 'Class settings' })).toBeVisible();
	await page.goto('/gallery/screen/scr-73c');
	for (const name of actions) await expect(entry.getByRole('button', { name }), name).toBeDisabled();
	await expect(entry.locator('[data-instruction]')).toHaveText(['Connect to publish, change the code or remove students.']);
	await expect(entry.locator('[data-status="needs-internet"]')).toHaveCount(0);
});

// SCR-74 (AF-41, audit L1021, L1024): "Done" has more room above it than Copy and Reset have between them, and the
// switch says the students already in the class stay.
test('code tools: Done set apart from Reset; the join switch says the students stay', async ({ page }) => {
	for (const width of [360, 1366]) {
		await page.setViewportSize({ width, height: 800 });
		await page.goto('/gallery/screen/scr-74a');
		const sheet = page.getByRole('dialog');
		const box = async (name: string) => (await sheet.getByRole('button', { name }).boundingBox())!;
		const [copy, reset, done] = [await box('Copy code'), await box('Reset code'), await box('Done')];
		const between = reset.y - (copy.y + copy.height);
		expect(done.y - (reset.y + reset.height), `${width}: room above Done`).toBeGreaterThanOrEqual(between + 8);
		await expect(sheet.getByRole('switch')).toBeVisible();
		await expect(sheet).toContainText('Students already in the class stay.');
	}
});

// SCR-75, SCR-79, SCR-88, SCR-89 (AF-44, OS-2, audit L1029, L1054, L1133, L1141): Remove, Unpublish, Excuse and Allow a
// redo are quiet buttons that only open their confirm, by tap and by keyboard, with the safe choice focused. The flag is
// the student's word with its date (OS-24); a student's name shows once, with the three buttons side by side at 1366 px.
test('row actions: each opens its confirm with the safe choice focused; flags by student', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const confirms = [
		['scr-75a', 'Remove', 'scr-76a', 'Keep in class'],
		['scr-79b', 'Unpublish', 'scr-79d', 'Keep published'],
		['scr-88b', 'Excuse', 'scr-88e', 'Keep as it is'],
		['scr-88b', 'Allow a redo', 'scr-88f', 'Keep as it is'],
		['scr-89a', 'Excuse', 'scr-88e', 'Keep as it is'],
		['scr-89a', 'Allow a redo', 'scr-88f', 'Keep as it is']
	];
	for (const [from, name, to, keep] of confirms) {
		for (const how of ['tap', 'keyboard']) {
			await page.goto(`/gallery/screen/${from}`);
			const button = entry.getByRole('button', { name, exact: true }).first();
			await expect(button, `${from} ${name}: a quiet button`).toHaveClass(/\bquiet\b/);
			if (how === 'tap') await button.click();
			else {
				await button.focus();
				await page.keyboard.press('Enter');
			}
			await expect(page, `${from} ${name} (${how}) opens its confirm`).toHaveURL(new RegExp(`/gallery/screen/${to}(\\?|$)`));
			const sheet = page.getByRole('dialog');
			await expect(sheet.getByRole('button', { name: keep }), `${to}: the safe choice has the focus`).toBeFocused();
			await expect(sheet.getByRole('button', { name, exact: true }), `${to}: the action is in the sheet`).toBeVisible();
		}
	}
	await page.goto('/gallery/screen/scr-75a');
	await expect(entry.getByRole('row', { name: /Bea Mendoza/ })).toContainText('3 of 5');
	await page.goto('/gallery/screen/scr-79b');
	const note = (await entry.getByText('Unpublish hides it from students.').boundingBox())!;
	expect(note.y, 'the note sits above Unpublish').toBeLessThan((await entry.getByRole('button', { name: 'Unpublish' }).boundingBox())!.y);
	await page.setViewportSize({ width: 1366, height: 800 });
	await page.goto('/gallery/screen/scr-89a');
	await expect(entry).toContainText('Student says the camera was wrong · Dec 8');
	await expect(entry.getByRole('heading', { name: 'Jun Perez' }), 'a name shows once').toHaveCount(1);
	const jun = entry.getByRole('region', { name: 'Jun Perez' });
	const ys = await Promise.all(['Passed by teacher', 'Excuse', 'Allow a redo'].map(async (n) => (await jun.getByRole('button', { name: n, exact: true }).last().boundingBox())!.y));
	expect(new Set(ys).size, 'Passed by teacher, Excuse and Allow a redo side by side').toBe(1);
});

// SCR-75, SCR-88b, SCR-89a (AF-44b, audit L1029, L1133, L1141): on a phone a student's name and Remove share the card's
// first line, with Remove's line under it; a row button is as wide as its words, so "Allow a redo" is one line at
// 1366 px in the three languages. At 360 px Excuse and Allow a redo need 347 px or more side by side and the flags row
// has 292, so there each takes its own line, still one line tall.
test('row buttons: name and Remove on one line, Remove says what it does, each button as wide as its words', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const box = async (l: Locator) => (await l.boundingBox())!;
	await page.setViewportSize({ width: 360, height: 800 });
	await page.goto('/gallery/screen/scr-75a');
	await expect(entry.getByRole('row', { name: /Ana Reyes/ })).toContainText('Remove takes the student out of this class.');
	for (const lang of ['en', 'fil', 'ceb']) {
		await page.goto(`/gallery/screen/scr-75a?lang=${lang}`);
		const ana = entry.getByRole('row', { name: /Ana Reyes/ });
		const [name, remove, why] = await Promise.all([ana.getByRole('rowheader'), ana.getByRole('button'), ana.locator('.note')].map(box));
		expect(remove.y, `scr-75a in ${lang}: Remove beside the name, not under it`).toBeLessThan(name.y + name.height);
		expect(Math.abs(name.y + name.height / 2 - (remove.y + remove.height / 2)), `scr-75a in ${lang}: the name level with Remove`).toBeLessThan(4);
		expect(remove.x, `scr-75a in ${lang}: Remove after the name`).toBeGreaterThanOrEqual(name.x + name.width);
		expect(why.y, `scr-75a in ${lang}: Remove's line under Remove`).toBeGreaterThanOrEqual(remove.y + remove.height);
		expect(why.width, `scr-75a in ${lang}: Remove's line as wide as Remove, never a letter a line`).toBeGreaterThanOrEqual(remove.width - 1);
	}
	const oneLine = async (where: Locator, what: string) => {
		const buttons = where.locator('.act .btn');
		await buttons.first().waitFor();
		const heights = await buttons.evaluateAll((els) => els.map((el) => Math.round(el.getBoundingClientRect().height)));
		expect.soft(heights, `${what}: every row button on one line`).toEqual(heights.map(() => 48));
	};
	for (const lang of ['en', 'fil', 'ceb']) {
		await page.setViewportSize({ width: 360, height: 800 });
		await page.goto(`/gallery/screen/scr-89a?lang=${lang}`);
		const jun = entry.getByRole('region', { name: 'Jun Perez' });
		await oneLine(jun, `scr-89a in ${lang} at 360 px`);
		await page.setViewportSize({ width: 1366, height: 800 });
		await page.goto(`/gallery/screen/scr-88b?lang=${lang}`);
		await oneLine(page.getByRole('dialog'), `scr-88b in ${lang} at 1366 px`);
	}
});

// SCR-82 to SCR-92 (AF-42, audit L1074 to L1115): the tray counts the camera items; Publish opens a recap of what goes
// live, with a warning when the window is shorter than the time limit; "Stop this exam for students" sits under Save;
// the cancel confirm counts the students; the teacher's pass shows the item's result first and opens unticked with Pass
// off (OS-20); the class settings buttons stop short of a banner; the export names its columns (OS-25) and its file.
test('exam builder and class settings: camera count, publish recap, stop under Save, unticked pass, export columns', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	await page.setViewportSize({ width: 360, height: 800 });
	await page.goto('/gallery/screen/scr-82a');
	await expect(entry.getByRole('region', { name: 'Picked signs' })).toContainText('Camera items: 5, without camera: 1');

	await page.goto('/gallery/screen/scr-83a');
	await entry.getByLabel('Time limit (minutes)').fill('30');
	await entry.getByRole('button', { name: 'Publish' }).click();
	const recap = page.getByRole('dialog', { name: 'Publish this exam?' });
	await expect(recap).toBeVisible();
	for (const line of ['Alphabet Check 2', 'Signs picked: 6', 'Time limit: 30 minutes', 'Opens', 'Thu, Dec 10, 9:00 AM', 'Thu, Dec 10, 5:00 PM'])
		await expect(recap, line).toContainText(line);
	await expect(recap.locator('[data-status="window-short"]')).toHaveCount(0);
	await recap.getByRole('button', { name: 'Publish' }).click();
	await expect(page, 'the recap Publish publishes').toHaveURL(/\/gallery\/screen\/scr-73b(\?|$)/);
	await page.goto('/gallery/screen/scr-83e');
	await expect(page.getByRole('dialog').locator('[data-status="window-short"]')).toHaveText('The exam is open for less time than its time limit.');

	await page.setViewportSize({ width: 1366, height: 800 });
	// Item 4 (audit L1088): with the close-time error, the Closes Time box stays level with its Date box.
	await page.goto('/gallery/screen/scr-83b');
	const closes = entry.getByRole('group', { name: 'Closes' });
	const [date, time] = [(await closes.getByLabel('Date').boundingBox())!, (await closes.getByLabel('Time').boundingBox())!];
	expect(Math.abs(time.y - date.y), 'Time level with Date').toBeLessThanOrEqual(1);
	await page.goto('/gallery/screen/scr-83c');
	const save = (await entry.getByRole('button', { name: 'Save changes' }).boundingBox())!;
	const stop = (await entry.getByRole('button', { name: 'Stop this exam for students' }).boundingBox())!;
	expect(stop.y, 'Stop sits under Save').toBeGreaterThanOrEqual(save.y + save.height);
	await expect(entry.getByRole('button', { name: 'Cancel exam' })).toHaveCount(0);

	await page.goto('/gallery/screen/scr-84a');
	await expect(page.getByRole('dialog')).toContainText('3 handed in, 2 taking it now');
	await page.goto('/gallery/screen/scr-84b');
	await expect(page.getByRole('dialog')).not.toContainText('taking it now');

	await page.goto('/gallery/screen/scr-90d');
	const pass = page.getByRole('dialog');
	await expect(pass.getByRole('checkbox')).not.toBeChecked();
	await expect(pass.getByRole('button', { name: 'Pass' })).toBeDisabled();
	const result = (await pass.locator('[data-status="not-passed"]').boundingBox())!;
	expect(result.y, 'the result before the effects').toBeLessThan((await pass.getByRole('list').boundingBox())!.y);
	await pass.getByRole('checkbox').check();
	await expect(pass.getByRole('button', { name: 'Pass' })).toBeEnabled();

	await page.goto('/gallery/screen/scr-91a');
	for (const name of ['Open leaderboard', 'Code tools'])
		expect((await entry.getByRole('button', { name }).boundingBox())!.width, name).toBeLessThanOrEqual(24 * 16);

	await page.goto('/gallery/screen/scr-92a');
	await expect(page.getByRole('dialog')).toContainText(
		'Columns: student name and one result per item. Skipped, excused and teacher-passed items are marked in words.'
	);
	await expect(page.getByRole('dialog')).toContainText('File name: Grade 9 FSL Club grades.xlsx');
});

// SCR-35 and SCR-36 (AF-32): only a finished course links to its certificate, and the link opens it (SCR-32; a guest
// gets SCR-33 from the app, the same event as SCR-31's); two badges a row on a phone; a lesson's stars sit inside its
// row; with no mistakes Shuffle comes before the empty card.
test('progress and practice: certificate link, two badges a row, stars inside the row, Shuffle first', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 800 });
	const entry = page.locator('[data-entry]');
	await page.goto('/gallery/screen/scr-35a');
	await expect(entry.locator('.badges > li')).toHaveCount(6);
	const tops = await entry.locator('.badges > li').evaluateAll((els) => els.map((el) => Math.round(el.getBoundingClientRect().top)));
	expect(tops[0], 'two badges share the first row at 360 px').toBe(tops[1]);
	const see = entry.getByRole('button', { name: 'See my certificate' });
	await expect(see, 'one link: only FSL Alphabet is finished').toHaveCount(1);
	await see.click();
	await expect(page).toHaveURL(/\/gallery\/screen\/scr-32/);

	await page.goto('/gallery/screen/scr-36');
	await expect(entry.getByRole('button', { name: /A to E/ }), 'the stars are inside the row').toContainText('3 of 3 stars');
	await page.goto('/gallery/screen/scr-36b');
	const shuffle = (await entry.getByRole('button', { name: /Shuffle/ }).boundingBox())!;
	expect(shuffle.y, 'Shuffle above the empty card').toBeLessThan((await entry.getByText('No mistakes to review yet').boundingBox())!.y);
});

// SCR-87 (AF-43, audit L1120, L1125): the ways on and a count come before the table; the students to follow up show
// first and the rest fold away; "1 Skipped (camera)" opens that camera item in Flags and camera items; offline it is
// only a mark.
test('class progress: actions and a count before the table, the rest folded, the skipped item opens its flag', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	for (const width of [360, 1366]) {
		await page.setViewportSize({ width, height: 800 });
		await page.goto('/gallery/screen/scr-87a');
		const table = entry.getByRole('table').first();
		const tableTop = (await table.boundingBox())!.y;
		for (const name of ['Exam results', 'Flags and camera items', 'Export grades'])
			expect((await entry.getByRole('button', { name }).boundingBox())!.y, `${width}: ${name} above the table`).toBeLessThan(tableTop);
		const count = entry.getByText('3 of 5 students have class work not started');
		expect((await count.boundingBox())!.y, `${width}: the count above the table`).toBeLessThan(tableTop);
		await expect(table.locator('tbody th')).toHaveText(['Ana Reyes', 'Jun Perez', 'Leo Diaz']);
		// On a laptop the skipped item's button sits under its score, so no result or name breaks onto a second line.
		// A result is one 24 px line; a name is one line of text (a name cell is as tall as its row).
		if (width === 1366) {
			for (const box of await table.locator('[data-status]').all())
				expect((await box.boundingBox())!.height, `${await box.innerText()} on one line`).toBeLessThan(36);
			const lines = await table.locator('tbody th').evaluateAll((heads) =>
				heads.map((th) => {
					const range = document.createRange();
					range.selectNodeContents(th);
					return `${th.textContent}: ${range.getClientRects().length}`;
				})
			);
			expect(lines, 'each name on one line').toEqual(['Ana Reyes: 1', 'Jun Perez: 1', 'Leo Diaz: 1']);
		}
		await expect(entry.getByText('Bea Mendoza')).toBeHidden();
		await entry.getByText('2 more students: all work started, no camera item skipped').click();
		await expect(entry.getByText('Bea Mendoza')).toBeVisible();
		await expect(entry.getByText('Maria Santos')).toBeVisible();
	}
	await entry.getByRole('button', { name: '1 Skipped (camera)' }).click();
	await expect(page, 'the skipped item opens Flags and camera items').toHaveURL(/\/gallery\/screen\/scr-89a(\?|$)/);
	const jun = entry.getByRole('region', { name: 'Jun Perez' }).locator('[data-status="skipped"]');
	await expect(jun, "Jun Perez's skipped camera item is listed").toHaveCount(1);
	await page.goto('/gallery/screen/scr-87d');
	await expect(entry.getByRole('button', { name: '1 Skipped (camera)' })).toHaveCount(0);
	await expect(entry.locator('[data-status="skipped"]')).toHaveText('1 Skipped (camera)');
});

// SCR-50d (AF-47, audit L803): on a laptop "Sign up with Google" keeps one line beside "Not now", in every language.
test('join a class as a guest: the sign-up button keeps one line on a laptop', async ({ page }) => {
	await page.setViewportSize({ width: 1366, height: 800 });
	for (const lang of LANGS) {
		await page.goto(`/gallery/screen/scr-50d?lang=${lang}`);
		const label = page.locator('[data-entry] .actions button').first().locator('span').last();
		const lines = await label.evaluate((span) => {
			const range = document.createRange();
			range.selectNodeContents(span);
			return range.getClientRects().length;
		});
		expect(lines, `${lang}: "${await label.innerText()}" on one line`).toBe(1);
	}
});

// A screen handed no sign-up event never asks the user to sign up (s2-19-fix, OS-4), in every language: the browser
// warning, the guest's Final Quest start and the certificate door. Android's twin: gallery/NoSignUpTest.kt.
test('no-signup screens: no line asks to sign up', async ({ page }) => {
	const noSignUp = entries.filter((e) => e.path.endsWith('-no-signup')).map((e) => e.path);
	expect(noSignUp.sort()).toEqual(['screen/scr-08-no-signup', 'screen/scr-29-guest-no-signup', 'screen/scr-33-no-signup']);
	const entry = page.locator('[data-entry]');
	for (const path of noSignUp) {
		for (const lang of LANGS) {
			await page.goto(`/gallery/${path}?lang=${lang}`);
			await entry.locator('[data-instruction]').waitFor();
			expect.soft(await entry.innerText(), `${path} (${lang})`).not.toMatch(/sign[ -]?up/i);
		}
	}
});

// Each sheet says what to do in its own case (s2-19-fix-2, OS-4 item 6): with no Add button the install sheet points
// to the browser menu; a lesson or the app to save asks to connect once. The Add and log-in cases keep their lines.
test('sheets: each case has its own line', async ({ page }) => {
	const entry = page.locator('[data-entry]');
	const cases: [string, string, string?][] = [
		['scr-42-no-add', 's42.ins.noadd'],
		['scr-42a', 's42.ins'],
		['scr-40', 's40.more', 's40.bubble'],
		['scr-40-lesson', 's40.more.lesson', 's40.bubble.lesson'],
		['scr-40-install', 's40.more.install', 's40.bubble.install']
	];
	for (const [id, ins, bubble] of cases) {
		await page.goto(`/gallery/screen/${id}`);
		await expect.soft(entry.locator('[data-instruction]'), `${id}: ${ins}`).toHaveText(home[ins as keyof typeof home].en);
		if (bubble) await expect.soft(entry.locator('[data-mascot] .bubble'), `${id}: ${bubble}`).toHaveText(home[bubble as keyof typeof home].en);
	}
	await page.goto('/gallery/screen/scr-42-no-add');
	await expect(entry.getByRole('button', { name: home['s42.add'].en })).toHaveCount(0);
});
