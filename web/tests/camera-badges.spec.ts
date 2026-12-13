// The badges a camera answer earns, in the camera stand-in build (S3-31aw; F-427; FR-58). The build's camera list holds
// one sign, sign-a, so Lesson 1 has one camera step and the Alphabet Final Quest is 19 quiz items + 1 camera item.
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import progress from '../../shared/text/progress.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { button, match, pick, playToCamera, say } from './lesson-play.ts';

/** A badge's English name (progress.json and session.json hold badge.<id>). */
const badge = (id: string) => ({ ...progress, ...session } as Record<string, { en: string }>)[`badge.${id}`].en;

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** A sign matched on its first try, as the notes store keeps it. */
const firstTry = (sign: string) => ({ sign, missed: false, missedAt: null, firstTryPass: true });

test('FR-58: Camera Pro, First Sign and Perfect Lesson from Lesson 1 with its camera sign matched first try', async ({ page }) => {
	// 9 first-try signs; the 10th, sign-a, is matched below (badges.cameraProSigns in shared/rules/numbers.json is 10).
	await seed(page, { settings: { lang: 'en', firstOpenDone: true }, notes: [...'bcdefghij'].map((c) => firstTry(`sign-${c}`)) });
	await setStandIn(page, [{ kind: 'matched' }]);
	await playToCamera(page);
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(page.getByText(say('s24.ins'))).toBeVisible();
	const line = page.getByText(say('s24.badge', 'en', { badge: '' }));
	for (const id of ['first', 'perfect', 'camera']) await expect(line).toContainText(badge(id));
});

test('FR-58: a guest passes the Alphabet Final Quest with its camera item matched and gets Alphabet Master', async ({ page }) => {
	await seed(page, { settings: { lang: 'en', firstOpenDone: true } });
	await setStandIn(page, [{ kind: 'matched' }]);
	await page.goto('/final-quest/final-alphabet');
	await button(page, 'btn.start').click();
	const next = button(page, 'btn.next');
	const isPick = page.getByText(say('s13.ins'));
	const isMatch = page.getByText(say('s14.ins'));
	const camera = page.getByText(say('s16.title')); // the camera item comes after the 19 quiz items
	for (;;) {
		await expect(isPick.or(isMatch).or(camera).first()).toBeVisible();
		if (await camera.isVisible()) break;
		await ((await isMatch.isVisible()) ? match : pick)(page, 'en', true);
		await next.click();
		await expect(next).toHaveCount(0); // the next item or the camera has no Next until it is answered
	}
	await button(page, 's16.on').click();
	await button(page, 'btn.start').click();
	await button(page, 'btn.next').click();
	await expect(page.getByText(say('s21.word'))).toBeVisible();
	await expect(page.getByText(badge('alpha'), { exact: true })).toBeVisible();
});
