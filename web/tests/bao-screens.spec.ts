import { expect, test, type Page } from '@playwright/test';
import { globSync, readFileSync } from 'node:fs';
import { blockOtherHosts } from './gallery-checks.ts';

// Bao on the screens outside the lesson (CH-11D), in the gallery build: each state the catalog maps shows its pose,
// face and line, only Hello moves and only once, reduced motion keeps him still, and with Bao hidden every one of
// these screens keeps its instruction and a way forward. He stands beside the certificate, never on it, and greets
// only on the first Home and quest-map visit, and never from the start of an exam to the end of its timer.
let otherHosts: string[] = [];
test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});
test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

const root = new URL('../../', import.meta.url);
const catalog = JSON.parse(readFileSync(new URL('shared/animations/bao/catalog.json', root), 'utf-8')) as {
	uses: Record<string, { body: string; face: string; cue?: string; states: Record<string, string> }>;
};
const english: Record<string, string> = {};
for (const f of globSync('shared/text/*.json', { cwd: root })) {
	const lines = JSON.parse(readFileSync(new URL(f.replaceAll('\\', '/'), root), 'utf-8')) as Record<string, { en: string }>;
	for (const [key, line] of Object.entries(lines)) english[key] = line.en;
}
const USES = ['welcome', 'next-step', 'offline', 'quest-ready', 'quest-passed', 'empty-progress'];
// The lesson's own states (SCR-19) belong to CH-11F.
const MAPPED = USES.flatMap((use) =>
	Object.entries(catalog.uses[use].states)
		.filter(([state]) => state !== 'scr-19')
		.map(([state, line]) => ({ use, state, line, ...catalog.uses[use] }))
);
const bao = (page: Page) => page.locator('[data-entry] [data-mascot]');
const open = async (page: Page, state: string, query = '') => {
	await page.goto(`/gallery/screen/${state}${query}`);
	// A sheet's entry box itself takes no room, so wait for it in the page, not on screen.
	await page.locator('[data-entry]').waitFor({ state: 'attached' });
};
const baoAnimations = (page: Page) =>
	page.evaluate(() =>
		document
			.getAnimations()
			.filter((a) => (a.effect as KeyframeEffect).target?.closest('[data-mascot]'))
			.map((a) => ({ cue: (a.effect as KeyframeEffect).target!.closest('[data-cue]')?.getAttribute('data-cue'), iterations: a.effect!.getComputedTiming().iterations }))
	);

test('bao: every screen state outside the lesson shows its catalog pose, face and line', async ({ page }) => {
	expect(MAPPED.map((m) => m.state).sort()).toEqual(['scr-01', 'scr-02', 'scr-09a', 'scr-10a', 'scr-26', 'scr-29a', 'scr-31a', 'scr-32', 'scr-35b', 'scr-36b', 'scr-40']);
	for (const { use, state, line, body, face } of MAPPED) {
		await open(page, state);
		await expect(bao(page), `${state} (${use})`).toHaveCount(1);
		await expect(bao(page), state).toBeVisible();
		await expect(bao(page), state).toHaveAttribute('data-mascot', body);
		await expect(bao(page), state).toHaveAttribute('data-face', face);
		await expect(bao(page).locator('.bubble'), state).toHaveText(english[line]);
		const broken = await bao(page).evaluate(async (el) => {
			const imgs = [...el.querySelectorAll('img')];
			await Promise.all(imgs.map((img) => img.decode().catch(() => undefined)));
			return imgs.filter((img) => img.naturalWidth === 0).length;
		});
		expect(broken, `${state}: pictures that did not load`).toBe(0);
	}
});

test('bao: he greets only on the first visit and stays off the certificate paper', async ({ page }) => {
	for (const state of ['scr-09b', 'scr-10b']) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
	await open(page, 'scr-32');
	await expect(bao(page)).toBeVisible();
	await expect(page.locator('[data-entry] article [data-mascot]'), 'Bao beside the certificate, never on it').toHaveCount(0);
});

// Every drawn state of a timed exam (UB-45): the start, the items, handing in, the review and a redo (screens-class).
const EXAM = ['55a', '55b', '55c', '55d', '55e', '56a', '56b', '56c', '56d', '56e', '56f', '56g', '57a', '57b', '58a', '58b', '62'];

test('bao: no Bao from the start of an exam to the end of its timer, nor on its results or a redo', async ({ page }) => {
	for (const state of EXAM.map((s) => `scr-${s}`)) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
});

// UB-46: never on the leaderboard, empty or not, nor on the flag, leave and removed sheets (screens-class: pose none).
test('bao: no Bao on the class leaderboard, the flag, leaving or being removed', async ({ page }) => {
	for (const state of ['scr-59a', 'scr-59b', 'scr-60a', 'scr-60b', 'scr-63a', 'scr-66']) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
});

// UB-52: on the teacher's screens only in an empty state or the first-time tip (scr-71b, scr-73a, scr-75b), never on a
// form, the work list, the students table or a sheet (screens-class: character on teacher screens).
test("bao: no Bao on the teacher's forms, lists, table and sheets", async ({ page }) => {
	for (const state of ['scr-71a', 'scr-72a', 'scr-72b', 'scr-72c', 'scr-73b', 'scr-73c', 'scr-74a', 'scr-74b', 'scr-74c', 'scr-74d', 'scr-75a', 'scr-76a', 'scr-76b']) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
	for (const state of ['scr-71b', 'scr-73a', 'scr-75b']) {
		await open(page, state);
		await expect(bao(page), `${state}: Bao beside the empty state`).toHaveCount(1);
	}
});

// UB-53: never in a builder (screens-class: character on teacher screens), not even beside "No sign matches".
test('bao: no Bao in the lesson builder or when assigning a lesson', async ({ page }) => {
	for (const state of ['scr-78a', 'scr-78b', 'scr-78c', 'scr-78d', 'scr-79a', 'scr-79b', 'scr-79c', 'scr-81a', 'scr-81b', 'scr-81c']) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
});

// UB-58: never in the exam builder, nor on the pass, cancel and export sheets or the class settings (screens-class).
test("bao: no Bao in the exam builder, the class settings or the teacher's sheets", async ({ page }) => {
	const states = ['82a', '82b', '82c', '83a', '83b', '83c', '83d', '84a', '84b', '90a', '90b', '90c', '91a', '91b', '92a', '92b', '92c'];
	for (const state of states.map((s) => `scr-${s}`)) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
});

// UB-59: never in a results table or the attempt sheet; only beside an empty state (screens-class).
test('bao: no Bao in the results tables or the attempt sheet', async ({ page }) => {
	for (const state of ['87a', '87c', '87d', '88a', '88b', '88c', '89a'].map((s) => `scr-${s}`)) {
		await open(page, state);
		await expect(bao(page), `${state}: no Bao`).toHaveCount(0);
	}
	for (const state of ['87b', '88d', '89b'].map((s) => `scr-${s}`)) {
		await open(page, state);
		await expect(bao(page), `${state}: Bao beside the empty state`).toHaveCount(1);
	}
});

test('bao: only Hello moves outside the lesson, once, and reduced motion keeps every screen still', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	for (const { state, cue } of MAPPED) {
		await open(page, state);
		const found = await baoAnimations(page);
		expect([...new Set(found.map((a) => a.cue))], `${state}: cues that play`).toEqual(cue ? [cue] : []);
		expect(found.every((a) => a.iterations === 1), `${state}: every cue plays once`).toBe(true);
	}
	await page.emulateMedia({ reducedMotion: 'reduce' });
	for (const { state } of MAPPED) {
		await open(page, state);
		expect(await baoAnimations(page), `${state}: Bao moves under reduced motion`).toEqual([]);
	}
});

test('bao: with Bao hidden, every mapped screen keeps its instruction and a way forward', async ({ page }) => {
	for (const { state } of MAPPED) {
		await open(page, state, '?character=off');
		await expect(bao(page), state).toBeHidden();
		await expect(page.locator('[data-entry] [data-instruction]').filter({ visible: true }).first(), `${state}: instruction`).toBeVisible();
		// The way forward: some visible control still leads to another screen.
		const controls = page.locator('[data-entry] :is(button, a[href]):not(:disabled)').filter({ visible: true });
		let led = false;
		for (let i = 0; !led && i < (await controls.count()); i++) {
			await controls.nth(i).click();
			led = await page.waitForURL((url) => !url.pathname.endsWith(`/${state}`), { timeout: 1500 }).then(() => true, () => false);
			if (!led) await open(page, state, '?character=off');
		}
		expect(led, `${state}: no control leads on with Bao hidden`).toBe(true);
	}
});
