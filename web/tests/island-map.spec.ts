import { expect, test } from '@playwright/test';

test('island sample keeps its locked reason and honours reduced motion', async ({ page }) => {
	await page.goto('/gallery/ui/Island');
	const sample = page.locator('[data-entry]');
	const open = sample.getByRole('button', { name: /Lesson 1/i }).first();
	const locked = sample.getByRole('button', { name: /Locked/i }).first();
	await expect(open).toBeEnabled();
	await expect(locked).toBeDisabled();
	await expect(locked).toContainText(/Opens after Lesson\s1/i);
	await expect(open.locator('[data-mascot="standing"]')).toBeVisible();
	await open.scrollIntoViewIfNeeded();
	await expect.poll(() => open.evaluate(el => el.getAnimations({ subtree: true }).length)).toBeGreaterThan(0);
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await expect.poll(() => sample.evaluate(el => el.getAnimations({ subtree: true }).length)).toBe(0);
	await expect(open.locator('img').first()).toBeVisible();
});
