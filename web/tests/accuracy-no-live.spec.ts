// LH-2 (FR-129, F-488): the Accuracy Test screen shows no camera frame, no drawing and no live layer, so nothing live
// can steer a tester's correct or wrong-on-purpose tries. It runs in the camera test build, a study build with the
// stand-in checker, where the page draws the real test screen.
import settings from '../../shared/text/settings.json' with { type: 'json' };
import { expect, setStandIn, test } from './app-fixture.ts';

test('accuracy-no-live: FR-129 the accuracy test screen has no camera frame, no canvas and no live layer', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await page.goto('/accuracy-test');
	await expect(page.getByText(settings['s43.title'].en).first()).toBeVisible();
	await expect(page.locator('[data-camera], canvas, .live-layer')).toHaveCount(0);
});
