import { expect, test, type Locator } from '@playwright/test';

// The map pieces (IM-8): Island, Sea and IslandMap in the gallery. Audit § 5 and lines 373 to 375.
const animations = (el: Locator) => el.evaluate(node => node.getAnimations({ subtree: true }).length);
// Every picture in place: an island's art has no size until it loads, so the labels under it move until then.
const artLoaded = (el: Locator) => el.locator('img').evaluateAll(imgs =>
	imgs.length > 0 && imgs.every(img => (img as HTMLImageElement).complete && (img as HTMLImageElement).naturalWidth > 0));

test('island keeps its locked reason and honours reduced motion', async ({ page }) => {
	await page.goto('/gallery/ui/Island');
	const entry = page.locator('[data-entry]');
	const open = entry.getByRole('button', { name: /Next/ }).first();
	const locked = entry.getByRole('button', { name: /Locked/ }).first();
	await expect(open).toBeEnabled();
	await expect(locked).toBeDisabled();
	await expect(locked).toContainText(/Opens after Lesson\s1/i);
	await expect(open.locator('[data-mascot="standing"]')).toBeVisible();
	await open.scrollIntoViewIfNeeded();
	await expect.poll(() => animations(open)).toBeGreaterThan(0);
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await expect.poll(() => animations(entry)).toBe(0);
	await expect(open.locator('img').first()).toBeVisible();
});

test('NFR-26 the island name is 14 px or more, and Mastered stays apart from In progress in grey', async ({ page }) => {
	await page.goto('/gallery/ui/Island');
	const entry = page.locator('[data-entry]');
	const size = await entry.locator('.name').first().evaluate(el => parseFloat(getComputedStyle(el).fontSize));
	expect(size).toBeGreaterThanOrEqual(14);
	// The grey value of each mark's fill, composited on its label (an empty fill shows the label).
	const grey = (status: string) => entry.locator(`.mark[data-status="${status}"]`).first().evaluate(el => {
		const rgb = (c: string) => (c.match(/[\d.]+/g) ?? []).map(Number);
		const lum = ([r, g, b]: number[]) => 0.2126 * r + 0.7152 * g + 0.0722 * b;
		const [r, g, b, a = 1] = rgb(getComputedStyle(el).backgroundColor);
		const under = rgb(getComputedStyle(el.parentElement!).backgroundColor);
		return a === 0 ? lum(under) : lum([r, g, b]);
	});
	expect(Math.abs((await grey('mastered')) - (await grey('in-progress')))).toBeGreaterThan(40);
});

test('Pause motion stops every animation; buttons and labels never move', async ({ page }) => {
	await page.goto('/gallery/ui/IslandMap');
	const map = page.locator('[data-entry] .sea').first();
	await map.scrollIntoViewIfNeeded();
	await expect.poll(() => animations(map)).toBeGreaterThan(0);
	await expect.poll(() => artLoaded(map)).toBe(true);

	const boxes = () => map.locator('button.island, button.island .label').evaluateAll(els =>
		els.map(el => { const r = el.getBoundingClientRect(); return [r.x, r.y, r.width, r.height]; }));
	const first = await boxes();
	expect(first.length).toBeGreaterThan(4);
	await page.waitForTimeout(1500);
	expect(await boxes()).toEqual(first);

	await map.getByRole('button', { name: 'Pause motion' }).click();
	await expect.poll(() => animations(map)).toBe(0);
	await map.getByRole('button', { name: 'Play motion' }).click();
	await expect.poll(() => animations(map)).toBeGreaterThan(0);
});

test('a hidden tab stops the motion', async ({ page }) => {
	await page.goto('/gallery/ui/Sea');
	const sea = page.locator('[data-entry] .sea').first();
	await expect.poll(() => animations(sea)).toBeGreaterThan(0);
	await page.evaluate(() => {
		Object.defineProperty(document, 'hidden', { configurable: true, get: () => true });
		document.dispatchEvent(new Event('visibilitychange'));
	});
	await expect.poll(() => animations(sea)).toBe(0);
});

// The quest map as a sea of islands (IM-9, SCR-10). Audit § 5 and lines 373 to 375 and 495.
test('SCR-10: the Pause choice is still there after a reload', async ({ page }) => {
	await page.goto('/gallery/screen/scr-10a');
	const sea = page.locator('[data-entry] .sea');
	await expect.poll(() => animations(sea)).toBeGreaterThan(0);
	await sea.getByRole('button', { name: 'Pause motion' }).click();
	await expect.poll(() => animations(sea)).toBe(0);
	await page.reload();
	await expect(sea.getByRole('button', { name: 'Play motion' })).toBeVisible();
	await page.waitForTimeout(500);
	expect(await animations(sea)).toBe(0);
});

test('SCR-10: FR-24 one island button per step in lesson order, each mark an icon and a word, Bao on your next island', async ({ page }) => {
	const islands = (p = page) => p.locator('[data-entry] button.island');
	await page.goto('/gallery/screen/scr-10b');
	await expect(islands()).toHaveText([/Lesson 1/, /Lesson 2/, /Lesson 3/, /Challenge/, /Final Quest/]);
	const marks = await islands().locator('.mark').evaluateAll((els) =>
		els.map((el) => [el.getAttribute('data-status'), !!el.querySelector('svg'), el.textContent?.trim()])
	);
	expect(marks).toEqual([
		['mastered', true, 'Mastered'],
		['completed', true, 'Completed'],
		['in-progress', true, 'In progress'],
		['locked', true, 'Locked'],
		['locked', true, 'Locked']
	]);
	// Tab order is lesson order: each Tab lands on the next island.
	await islands().first().focus();
	for (const name of [/Lesson 2/, /Lesson 3/, /Challenge/, /Final Quest/]) {
		await page.keyboard.press('Tab');
		await expect(page.locator(':focus')).toHaveText(name);
	}
	await expect(islands().nth(2)).toHaveAttribute('aria-current', 'step');
	await expect(page.locator('[data-entry] [data-mascot]')).toHaveCount(0);

	await page.goto('/gallery/screen/scr-10a');
	await expect(islands().first().locator('.mark')).toHaveText('Not started');
	await expect(page.locator('[data-entry] [aria-current="step"] [data-mascot]')).toHaveCount(1);
});

test('SCR-10: your next island is in view when the map opens', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 640 });
	await page.goto('/gallery/screen/scr-10b');
	await expect(page.locator('[data-entry] [aria-current="step"] .label')).toBeInViewport({ ratio: 1 });
});

test('SCR-10: the map uses two columns at 1366 px, one on a phone', async ({ page }) => {
	const columns = () => page.locator('[data-entry] .sea .map').evaluate((el) => getComputedStyle(el).gridTemplateColumns.split(' ').length);
	await page.setViewportSize({ width: 1366, height: 900 });
	await page.goto('/gallery/screen/scr-10a');
	expect(await columns()).toBe(2);
	await page.setViewportSize({ width: 360, height: 640 });
	await expect.poll(columns).toBe(1);
});

test('SCR-10: island words are real text in Cebuano', async ({ page }) => {
	await page.goto('/gallery/screen/scr-10a?lang=ceb');
	await expect(page.locator('[data-entry] button.island').first()).toContainText('Leksyon 1');
	await expect(page.locator('[data-entry] button.island .scene').first()).toHaveAttribute('aria-hidden', 'true');
});

// Home as a light sea chart (IM-11, SCR-09): the four courses, each its first island along the route (D18-3).
test('SCR-09: one island button per course, the unlock rule seen once and kept in each locked name', async ({ page }) => {
	await page.goto('/gallery/screen/scr-09a');
	const entry = page.locator('[data-entry]');
	const islands = entry.locator('.sea button.island');
	await expect(islands).toHaveText([/FSL Alphabet/, /Everyday FSL/, /FSL for School/, /FSL for Healthcare/]);
	const rule = 'Opens when FSL Alphabet has a star in every lesson.';
	await expect(islands.first()).not.toHaveAttribute('aria-disabled');
	for (const i of [1, 2, 3]) {
		await expect(islands.nth(i)).toHaveAttribute('aria-disabled', 'true');
		await expect(islands.nth(i)).toHaveAccessibleName(/Locked.*Opens when FSL Alphabet has a star in every lesson/);
	}
	const seen = await entry.evaluate((el, line) => Array.from(el.querySelectorAll('*'))
		.filter(e => e.childElementCount === 0 && e.textContent?.trim() === line && e.getBoundingClientRect().width > 1).length, rule);
	expect(seen).toBe(1);

	await page.goto('/gallery/screen/scr-09b');
	await expect(islands.nth(1)).toHaveAttribute('aria-current', 'step');
	await expect(islands.nth(1)).toContainText('Next');
	await expect(entry.getByText(rule)).toHaveCount(0);
});

test('SCR-09: the chart is still, with no Pause button, and no taller than one phone screen', async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 640 });
	await page.goto('/gallery/screen/scr-09b');
	const sea = page.locator('[data-entry] .sea');
	await sea.scrollIntoViewIfNeeded();
	await expect.poll(() => artLoaded(sea)).toBe(true);
	expect((await sea.boundingBox())!.height).toBeLessThanOrEqual(640);
	await page.waitForTimeout(500);
	expect(await animations(sea)).toBe(0);
	await expect(sea.getByRole('button', { name: /motion/ })).toHaveCount(0);
});

test('SCR-09: the four courses show four different island files', async ({ page }) => {
	await page.goto('/gallery/screen/scr-09a');
	const art = page.locator('[data-entry] .sea img.land');
	await expect(art).toHaveCount(4);
	const srcs = await art.evaluateAll(imgs => imgs.map(img => (img as HTMLImageElement).src));
	// The file names (a build adds a hash after the name), then what is in them.
	const names = ['stepping-stone-islet', 'welcome-jetty', 'schoolhouse', 'checkup-station'];
	expect(srcs.map(src => names.find(name => src.includes(name)))).toEqual(names);
	const hashes = await page.evaluate(urls => Promise.all(urls.map(async url => {
		const sum = await crypto.subtle.digest('SHA-256', await (await fetch(url)).arrayBuffer());
		return Array.from(new Uint8Array(sum), b => b.toString(16).padStart(2, '0')).join('');
	})), srcs);
	expect(new Set(hashes).size).toBe(4);
});

test('SCR-09: no word of the chart breaks across two lines at 320 and 360 px, in all three languages', async ({ page }) => {
	for (const width of [320, 360]) for (const lang of ['en', 'fil', 'ceb']) for (const screen of ['scr-09a', 'scr-09b']) {
		await page.setViewportSize({ width, height: 640 });
		await page.goto(`/gallery/screen/${screen}?lang=${lang}`);
		await expect(page.locator('[data-entry] .sea img.land')).toHaveCount(4);
		// Each word's line boxes: a word on two lines has two tops. The hidden "Opens ..." lines are left out.
		const split = await page.locator('[data-entry] .sea').evaluate(sea => {
			const found: string[] = [];
			const walk = document.createTreeWalker(sea, NodeFilter.SHOW_TEXT);
			for (let node = walk.nextNode(); node; node = walk.nextNode()) {
				if (node.parentElement?.closest('.opens')) continue;
				for (const word of (node.textContent ?? '').matchAll(/\S+/g)) {
					const range = document.createRange();
					range.setStart(node, word.index);
					range.setEnd(node, word.index + word[0].length);
					if (new Set(Array.from(range.getClientRects(), r => Math.round(r.top))).size > 1) found.push(word[0]);
				}
			}
			return found;
		});
		expect(split, `${screen} ${lang} at ${width} px`).toEqual([]);
	}
});
