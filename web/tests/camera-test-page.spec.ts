// The Sign Check test page (sign-check-test-page; FR-54, FR-42, NFR-20). Two builds: the camera test build, whose stand-in
// checker answers as scripted (its camera list holds the letter A only), and the ordinary dev build at 4173, with the real
// checker and its 26 letters on a plain grey picture, which shows no hand. A normal build has no such page: verify.py web.
import type { Page } from '@playwright/test';
import numbers from '../../shared/rules/numbers.json' with { type: 'json' };
import settings from '../../shared/text/settings.json' with { type: 'json' };
import text from '../src/lib/features/signchecktest/text/signchecktest.json' with { type: 'json' };
import type { StandInStep } from '../src/lib/signcheck/standin.ts';
import { expect, seed, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts, LANGS, lookProblems, watchOwnBodies } from './gallery-checks.ts';
import { button, say } from './lesson-play.ts';
import { offlineReady } from './offline-fixture.ts';

const DEV = 'http://localhost:4173';
const ADDRESS = '/sign-check-test';
const w = (key: keyof typeof text, lang: (typeof LANGS)[number] = 'en') => text[key][lang];
const tap = (page: Page, name: string) => page.getByRole('button', { name, exact: true }).click();
const letter = (page: Page, l: string) => page.locator('.letters button').filter({ hasText: new RegExp(`^\\s*${l}(\\d|$)`) });
const result = (page: Page) => page.locator('[data-result]');
const LETTER_A = { en: 'Letter A', fil: 'Letrang A', ceb: 'Letra A' };
const wrongOnPurpose = (page: Page, lang: (typeof LANGS)[number] = 'en') => page.getByRole('radio', { name: w('sctest.choiceOther', lang) });
const cameraOn = (page: Page) => page.locator('[data-status="camera-on"]');

let otherHosts: string[] = [];
let own: string[][] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!, [new URL(DEV).host]);
	own = [await watchOwnBodies(context, baseURL!), await watchOwnBodies(context, DEV)];
});

test.afterEach(async ({ page }) => {
	await page.close();
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
	expect(own, 'own host: requests that sent something').toEqual([[], []]);
});

/** Every row of every store of the learner's database, and the names of every database. */
const learnerData = (page: Page) =>
	page.evaluate(async () => {
		const db = await new Promise<IDBDatabase>((done) => {
			const open = indexedDB.open('fsl-quest');
			open.onsuccess = () => done(open.result);
		});
		const rows: Record<string, unknown> = {};
		for (const name of db.objectStoreNames)
			rows[name] = await new Promise((done) => {
				const all = db.transaction(name).objectStore(name).getAll();
				all.onsuccess = () => done(all.result);
			});
		db.close();
		return { rows, names: (await indexedDB.databases()).map((d) => d.name).sort() };
	});

async function openWith(page: Page, script: StandInStep[], opts?: Parameters<typeof setStandIn>[2]) {
	await setStandIn(page, script, opts);
	await page.goto(ADDRESS);
}

test('test-page: matched, a miss with its reason and a try that saw no hand are said and counted, and stay after a reload', async ({ page }) => {
	await openWith(page, [{ kind: 'matched' }, { kind: 'not-matched', hint: 'slower' }, { kind: 'cant-see', reason: 'no-hand' }]);
	await letter(page, 'A').click();
	await expect(result(page)).toContainText(say('s21.line', 'en', { sign: LETTER_A.en }));
	await expect(cameraOn(page)).toBeVisible();
	await button(page, 'btn.tryagain').click();
	await expect(result(page)).toContainText(w('sctest.missed'));
	await expect(result(page)).toContainText(say('s22.hint.slower'));
	await tap(page, w('sctest.next'));
	await expect(result(page)).toContainText(say('s20b.alert.nohand'));
	await expect(letter(page, 'A')).toHaveText('A1/3');
	await page.reload();
	await expect(letter(page, 'A')).toHaveText('A1/3');
	await expect(cameraOn(page)).toHaveCount(0);
});

for (const reason of ['too-far', 'too-dark', 'partly-out'] as const) {
	test(`test-page: ${reason} is said in the lesson's own words`, async ({ page }) => {
		await openWith(page, [{ kind: 'cant-see', reason }]);
		await letter(page, 'A').click();
		await expect(result(page)).toContainText(w('sctest.missed'));
		await expect(result(page)).toContainText(say(`s20b.alert.${reason.replace('-', '')}`));
	});
}

test('FR-41 test-page: each outcome has its own message, which names only the asked letter; closer or farther is never said', async ({ page }) => {
	await openWith(page, [{ kind: 'matched' }, { kind: 'not-matched', hint: 'distance' }, { kind: 'not-matched', hint: 'distance' }, { kind: 'matched' }, { kind: 'cant-see', reason: 'no-hand' }]);
	const a = LETTER_A.en;
	const said = async (outcome: string, title: string, ...lines: string[]) => {
		await expect(result(page)).toHaveAttribute('data-outcome', outcome);
		await expect(result(page).locator('p')).toHaveText([title, ...lines]);
	};
	await button(page, 'btn.start').click();
	await said('matched', say('s21.bubble'), say('s21.line', 'en', { sign: a }));
	await button(page, 'btn.tryagain').click();
	await said('missed', w('sctest.missed'), `Look at the photo of ${a}, then try again.`);
	await wrongOnPurpose(page).check();
	// The last try's message stays as it was; the steps say what the next one asks for.
	await said('missed', w('sctest.missed'), `Look at the photo of ${a}, then try again.`);
	await expect(page.locator('ol li').first()).toHaveText(`The page asks for ${a}.`);
	await expect(page.locator('ol li').last()).toHaveText(`Tap Try again, then sign that letter, not ${a}.`);
	await page.getByRole('combobox', { name: w('sctest.signed') }).selectOption('S');
	await button(page, 'btn.tryagain').click();
	await said('refused', w('sctest.refused'), `It did not accept a different letter as ${a}.`);
	await button(page, 'btn.tryagain').click();
	await said('accepted', w('sctest.accepted'), `It accepted a different letter as ${a}.`);
	await button(page, 'btn.tryagain').click();
	await said('unseen', w('sctest.unseen'), say('s20b.alert.nohand'), w('sctest.unseenLine'));
});

test('test-page: a wrong try names the letter really signed, Copy results gives plain text, and Clear counts starts over', async ({ page, context }) => {
	await context.grantPermissions(['clipboard-read', 'clipboard-write', 'camera']);
	await openWith(page, [{ kind: 'matched' }, { kind: 'matched' }]);
	await letter(page, 'A').click();
	await expect(letter(page, 'A')).toHaveText('A1/1');
	await wrongOnPurpose(page).check();
	await page.getByRole('combobox', { name: w('sctest.signed') }).selectOption('S');
	await letter(page, 'A').click();
	await expect(page.getByText('A asked, S signed: 1 of 1 matched')).toBeVisible();
	// The correct count is as it was.
	await expect(letter(page, 'A')).toHaveText('A1/1');
	await tap(page, w('sctest.copy'));
	await expect(page.getByText(w('sctest.copied'))).toBeVisible();
	const copied = await page.evaluate(() => navigator.clipboard.readText());
	expect(copied.replaceAll('\r', '')).toMatch(/Checker file: version \d+ \([0-9a-f]{12}\)\n[^]*A: 1 of 1\n[^]*A asked, S signed: 1 of 1 accepted\n[^]*\nBrowser: Mozilla\/5\.0 [^\n]+$/);
	await tap(page, settings['s43.clear'].en);
	await expect(letter(page, 'A')).toHaveText('A1/1');
	await tap(page, w('sctest.clearSure'));
	await expect(letter(page, 'A')).toHaveText('A');
	await expect(page.getByText('A asked, S signed')).toHaveCount(0);
});

test.describe('on a phone', () => {
	test.use({ isMobile: true, hasTouch: true, viewport: { width: 390, height: 780 } });
	test('FR-46 test-page: a refused camera on a phone names its settings, never an icon in the address bar', async ({ page }) => {
		await openWith(page, [], { failStart: 'refused' });
		await letter(page, 'A').click();
		await expect(result(page)).toContainText(say('s17b.msg.blocked'));
		await expect(result(page)).not.toContainText(say('s17.web'));
	});
});

test('FR-46 test-page: a refused camera is said with the way to fix it, and nothing is counted', async ({ page }) => {
	await openWith(page, [], { failStart: 'refused' });
	await letter(page, 'A').click();
	await expect(result(page)).toContainText(say('s17a.title'));
	await expect(result(page)).toContainText(say('s17.web'));
	await expect(button(page, 'btn.tryagain')).toBeEnabled();
	await expect(letter(page, 'A')).toHaveText('A');
});

test('test-page: tries change nothing the learner has: lessons, stars, badges, notes, settings and the study counts', async ({ page }) => {
	await seed(page, {
		best: { id: 'lesson-alphabet-1', quiz: 5, stars: 3, points: 50, completed: true, quizPassed: true, signCheckPassed: false, passedAt: '2026-12-06T09:00:00.000Z' }
	});
	const before = await learnerData(page);
	expect(before.rows).toMatchObject({ best: [{ id: 'lesson-alphabet-1' }] });
	await openWith(page, [{ kind: 'matched' }, { kind: 'not-matched', hint: 'light' }]);
	await letter(page, 'A').click();
	await expect(result(page)).toHaveAttribute('data-outcome', 'matched');
	await button(page, 'btn.tryagain').click();
	await expect(letter(page, 'A')).toHaveText('A1/2');
	expect(await learnerData(page)).toEqual(before);
	// What the page does keep: its one key, with counts in it and no hand point or picture.
	const kept: Record<string, string> = await page.evaluate(() => ({ ...(localStorage as unknown as Record<string, string>) }));
	expect(Object.keys(kept)).toEqual(['FSLQ-TEST-PAGE']);
	expect(Object.keys(JSON.parse(kept['FSLQ-TEST-PAGE']) as object).sort()).toEqual(['files', 'frames', 'ms', 'rows', 'size']);
});

test('test-page: a browser that blocks site data still opens the page, and it counts until it is closed', async ({ page }) => {
	await page.addInitScript(() =>
		Object.defineProperty(window, 'localStorage', {
			get: () => {
				throw new DOMException('blocked', 'SecurityError');
			}
		})
	);
	await openWith(page, [{ kind: 'matched' }]);
	await letter(page, 'A').click();
	await expect(letter(page, 'A')).toHaveText('A1/1');
});

// The real checker on the fake camera, in the dev build.
async function openDev(page: Page) {
	// Keeps the page's camera tracks, to see them end.
	await page.addInitScript(() => {
		const tracks: MediaStreamTrack[] = ((window as unknown as { __tracks: MediaStreamTrack[] }).__tracks = []);
		const ask = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
		navigator.mediaDevices.getUserMedia = async (c) => {
			const s = await ask(c);
			tracks.push(...s.getTracks());
			return s;
		};
	});
	await page.goto(DEV + ADDRESS);
}
const tracks = (page: Page) => page.evaluate(() => (window as unknown as { __tracks: MediaStreamTrack[] }).__tracks.map((t) => t.readyState));

test('test-page: the dev build has all 26 letters; a try with no hand says so, and the next letter uses the same camera', async ({ page }) => {
	test.slow();
	await openDev(page);
	await expect(page.locator('.letters button')).toHaveText([...'ABCDEFGHIJKLMNOPQRSTUVWXYZ']);
	await expect(page.locator('[data-status="no-camera-check"]')).toHaveCount(0);
	await letter(page, 'U').click();
	await expect(result(page)).toContainText(say('s20b.alert.nohand'), { timeout: 40_000 });
	await expect(letter(page, 'U')).toHaveText('U0/1');
	await tap(page, w('sctest.next'));
	await expect(page.getByText(say('s20.now', 'en', { sign: 'Letter V' }))).toBeVisible();
	expect(await tracks(page)).toEqual(['live']);
});

test('FR-45 test-page: on a first visit a hand file slower than the short load limit is waited for, and the try starts', async ({ page, context }) => {
	test.slow();
	await context.route('**/models/hand_landmarker.*', async (route) => {
		await new Promise((done) => setTimeout(done, (numbers.signCheck.loadLimitSeconds + 3) * 1000));
		await route.continue();
	});
	await openDev(page);
	const tapped = Date.now();
	await letter(page, 'A').click();
	await expect(page.locator('[data-camera="signing"] video')).toBeVisible({ timeout: 40_000 });
	expect(Date.now() - tapped).toBeGreaterThan(numbers.signCheck.loadLimitSeconds * 1000);
});

const OFF: Record<string, (page: Page) => Promise<void>> = {
	'the Turn off button': (page) => tap(page, w('sctest.off')),
	'a hidden tab': (page) =>
		page.evaluate(() => {
			Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => 'hidden' });
			document.dispatchEvent(new Event('visibilitychange'));
		}),
	'leaving the page': (page) => button(page, 'btn.back').click()
};
for (const [how, off] of Object.entries(OFF)) {
	test(`FR-54 test-page: ${how} ends the camera within a second`, async ({ page }) => {
		test.slow();
		await openDev(page);
		await letter(page, 'A').click();
		await expect(page.locator('[data-camera="signing"] video')).toBeVisible({ timeout: 40_000 });
		expect(await tracks(page)).toEqual(['live']);
		await off(page);
		await expect.poll(() => tracks(page), { timeout: 1000 }).toEqual(['ended']);
		await expect(cameraOn(page)).toHaveCount(0);
	});
}

test('FR-120 test-page: it opens and checks a sign with no network once the site is ready offline', async ({ page, context }) => {
	test.slow();
	await page.goto(DEV);
	await offlineReady(page);
	await context.setOffline(true);
	await openDev(page);
	await letter(page, 'A').click();
	await expect(result(page)).toContainText(say('s20b.alert.nohand'), { timeout: 40_000 });
});

test('test-page: on a laptop everything is in view with no scrolling; on a phone the camera, the result and Next letter are', async ({ page }) => {
	await page.setViewportSize({ width: 1366, height: 768 });
	await page.goto(DEV + ADDRESS);
	for (const part of [page.locator('[data-camera]'), page.locator('.photo'), result(page), letter(page, 'Y'), page.getByRole('button', { name: w('sctest.copy') })])
		await expect(part).toBeInViewport({ ratio: 1 });
	// Also with the steps of a wrong letter open.
	await wrongOnPurpose(page).check();
	await expect(page.getByRole('button', { name: w('sctest.copy') })).toBeInViewport({ ratio: 1 });
	await page.setViewportSize({ width: 360, height: 640 });
	// From a letter at the bottom, the tap brings the camera back.
	await letter(page, 'Y').scrollIntoViewIfNeeded();
	await letter(page, 'Y').click();
	for (const part of [page.locator('[data-camera]'), page.locator('.photo'), result(page), page.getByRole('button', { name: w('sctest.next') })])
		await expect(part).toBeInViewport({ ratio: 1 });
});

for (const lang of LANGS) {
	test(`test-page: the page passes the look checks (${lang})`, async ({ page }) => {
		test.slow();
		await page.emulateMedia({ reducedMotion: 'reduce' });
		await seed(page, { settings: { lang } });
		const outcomes = ['matched', 'missed', 'refused', 'accepted', 'unseen'];
		await openWith(page, [{ kind: 'matched' }, { kind: 'not-matched', hint: 'slower' }, { kind: 'not-matched', hint: 'distance' }, { kind: 'matched' }, { kind: 'cant-see', reason: 'partly-out' }]);
		for (const outcome of outcomes) {
			if (outcome === 'refused') await wrongOnPurpose(page, lang).check();
			await letter(page, 'A').click();
			await expect(result(page)).toHaveAttribute('data-outcome', outcome);
			if (outcome !== 'unseen') await expect(result(page)).toContainText(LETTER_A[lang]);
			expect(await lookProblems(page, '.app'), outcome).toEqual([]);
		}
	});
}
