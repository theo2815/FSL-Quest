// LH-2 (FR-129, F-488): the Accuracy Test page shows no camera frame, no drawing and no live layer, so nothing live can
// steer a tester's correct or wrong-on-purpose tries. What this spec cannot see: the test builds are not study builds,
// so the study wall leaves the page empty past its route file; the test screen itself is held by the lint wall
// (eslint.config.js: no openLive, no Live* import in the accuracytest feature, its route and the recorder).
import { expect, test } from './app-fixture.ts';

test('accuracy-no-live: FR-129 the accuracy test page has no camera frame, no canvas and no live layer', async ({ page }) => {
	const answer = await page.goto('/accuracy-test', { waitUntil: 'networkidle' });
	expect(answer?.status()).toBe(200);
	await expect(page.locator('[data-camera], canvas, .live-layer')).toHaveCount(0);
});
