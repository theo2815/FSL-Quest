import { expect, test, type Locator } from '@playwright/test';

// The map pieces (IM-8): Island, Sea and IslandMap in the gallery. Audit § 5 and lines 373 to 375.
const animations = (el: Locator) => el.evaluate(node => node.getAnimations({ subtree: true }).length);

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

test('the island name is 14 px or more, and Mastered stays apart from In progress in grey', async ({ page }) => {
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
