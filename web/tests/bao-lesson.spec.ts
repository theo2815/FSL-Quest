import { expect, test, type Page } from '@playwright/test';
import { blockOtherHosts } from './gallery-checks.ts';

// Bao on the lesson island (CH-11F), in the gallery build: the lesson moments change his face and line while he stays
// standing, and a new completion hops once, crosses walk-swim-walk and welcomes the learner on the next island.
// Continue, Skip crossing, reduced motion and a hidden Bao each work during the hop and the crossing.
let otherHosts: string[] = [];
test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});
test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

const SUMMARY = '/gallery/screen/scr-24a';
const COMPLETED = "You finished this lesson! Let's cross to the next island.";
const WELCOME = 'Welcome to Island 2! Ready to learn F to J?';
const bao = (page: Page) => page.locator('[data-entry] [data-mascot]');
const crossing = (page: Page) => page.locator('[data-entry] [data-phase]');
const skip = (page: Page) => page.getByRole('button', { name: 'Skip crossing' });
const next = (page: Page) => page.locator('[data-entry]').getByRole('button', { name: 'Continue' });
// Only Bao's own motion counts: the sea of SCR-10b (IM-9) moves on its own after Continue.
const running = (page: Page) =>
	page.evaluate(() => document.getAnimations().filter((a) => a.playState === 'running' && (a.effect as KeyframeEffect).target?.closest('[data-mascot]')).length);

/** Open the summary with full motion and hold the crossing in the phase asked for, its motion paused. */
async function holdIn(page: Page, phase: 'hop' | 'cross', path = SUMMARY) {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	await page.goto(path);
	await page.waitForFunction((phase) => {
		if (document.querySelector<HTMLElement>('[data-phase]')?.dataset.phase !== phase) return false;
		for (const a of document.getAnimations()) a.pause();
		return true;
	}, phase);
}

async function expectWelcome(page: Page) {
	await expect(crossing(page)).toHaveAttribute('data-phase', 'away');
	await expect(crossing(page)).toHaveAttribute('data-face', 'happy');
	await expect(crossing(page)).not.toHaveAttribute('data-cue');
	await expect(crossing(page).locator('.bubble')).toHaveText(WELCOME);
	expect(await page.getByText(WELCOME).count(), 'the welcome shows once').toBe(1);
	await expect(page.getByText(COMPLETED), 'the completion line is cleared').toHaveCount(0);
	await expect(skip(page)).toHaveCount(0);
	const moving = () => page.evaluate(() => document.getAnimations().filter((a) => (a.effect as KeyframeEffect).target?.closest('[data-phase]')).length);
	await expect.poll(moving, { timeout: 1000 }).toBe(0);
}

test('bao: the lesson moments change face and line, and Bao stays standing and still', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	const moments = [
		['scr-11', 'happy', "Ready? Let's learn the first sign together."],
		['scr-12a', 'happy', "Welcome back! Let's pick up where you left off."],
		['scr-13b', 'excited', 'You got it!'],
		['scr-13c', 'almost', 'Take your time. You can watch the sign again.']
	];
	for (const [state, face, line] of moments) {
		await page.goto(`/gallery/screen/${state}`);
		await expect(bao(page), state).toHaveAttribute('data-mascot', 'standing');
		await expect(bao(page), state).toHaveAttribute('data-face', face);
		await expect(bao(page), state).not.toHaveAttribute('data-cue');
		await expect(bao(page).locator('.bubble'), state).toHaveText(line);
		await expect(crossing(page), `${state}: a lesson moment never crosses`).toHaveCount(0);
		const moving = await page.evaluate(() => document.getAnimations().filter((a) => (a.effect as KeyframeEffect).target?.closest('[data-mascot]')).length);
		expect(moving, `${state}: Bao keeps his feet planted`).toBe(0);
	}
});

test('bao: a new completion hops once, crosses walk-swim-walk, and welcomes on the next island', async ({ page }) => {
	await holdIn(page, 'hop');
	await expect(crossing(page)).toHaveAttribute('data-face', 'proud');
	await expect(crossing(page)).toHaveAttribute('data-cue', 'completion-crossing');
	await expect(crossing(page).locator('.bubble')).toHaveText(COMPLETED);
	await expect(next(page), 'Continue is there at once').toBeEnabled();
	// One hop, above the spot he took off from, on this island (the left of the scene).
	const hop = await page.evaluate(() => {
		const standing = document.querySelector<HTMLElement>('[data-phase] .standing')!;
		const scene = document.querySelector<HTMLElement>('[data-phase] .scene')!.getBoundingClientRect();
		const anim = document.getAnimations().find((a) => (a.effect as KeyframeEffect).target === standing)!;
		anim.currentTime = 0;
		const ground = standing.getBoundingClientRect();
		anim.currentTime = (anim.effect!.getComputedTiming().duration as number) / 2;
		const top = standing.getBoundingClientRect();
		anim.finish();
		return { iterations: anim.effect!.getComputedTiming().iterations, rise: ground.top - top.top, at: (ground.left + ground.width / 2 - scene.left) / scene.width };
	});
	expect(hop.iterations).toBe(1);
	expect(hop.rise, 'the hop rises').toBeGreaterThan(2);
	expect(hop.at, 'he starts on this island').toBeLessThan(0.3);
	// The crossing, sampled along its own clock: walk, swim, walk, the completion line still readable.
	await expect(crossing(page)).toHaveAttribute('data-phase', 'cross');
	await expect(crossing(page).locator('.bubble')).toHaveText(COMPLETED);
	const legs = await page.evaluate(() => {
		const root = document.querySelector('[data-phase]')!;
		const anims = document.getAnimations().filter((a) => root.contains((a.effect as KeyframeEffect).target) && a.effect!.getComputedTiming().iterations === 1);
		const total = anims[0].effect!.getComputedTiming().duration as number;
		const seen: string[] = [];
		for (let at = 0; at <= total; at += total / 100) {
			for (const a of anims) {
				a.pause();
				a.currentTime = Math.min(at, total - 1);
			}
			const shown = (sel: string) => getComputedStyle(root.querySelector(sel)!).visibility === 'visible' && getComputedStyle(root.querySelector(sel)!).display !== 'none';
			const leg = shown('.walker') ? 'walk' : shown('.swimmer') ? 'swim' : 'none';
			if (seen.at(-1) !== leg) seen.push(leg);
		}
		for (const a of anims) a.finish();
		return seen;
	});
	expect(legs).toEqual(['walk', 'swim', 'walk']);
	await expectWelcome(page);
	const landed = await page.evaluate(() => {
		const standing = document.querySelector<HTMLElement>('[data-phase] .standing')!.getBoundingClientRect();
		const scene = document.querySelector<HTMLElement>('[data-phase] .scene')!.getBoundingClientRect();
		return (standing.left + standing.width / 2 - scene.left) / scene.width;
	});
	expect(landed, 'he lands on the next island').toBeGreaterThan(0.7);
});

test('bao: Skip crossing lands Bao with the welcome during the hop and the crossing, from the keyboard too', async ({ page }) => {
	for (const phase of ['hop', 'cross'] as const) {
		await holdIn(page, phase);
		await skip(page).focus();
		await page.keyboard.press('Enter');
		await expectWelcome(page);
		await expect(next(page), `after Skip in the ${phase}, focus goes on to Continue`).toBeFocused();
	}
	await holdIn(page, 'cross');
	await skip(page).click();
	await expectWelcome(page);
});

test('bao: Continue works during the hop and the crossing, and the motion stops on leaving', async ({ page }) => {
	for (const phase of ['hop', 'cross'] as const) {
		await holdIn(page, phase);
		await page.evaluate(() => document.getAnimations().forEach((a) => a.play()));
		await next(page).click();
		await expect(page, `Continue in the ${phase}`).toHaveURL(/scr-10b/);
		await expect(page.locator('[data-phase]')).toHaveCount(0);
		// Count once the quest map is drawn, or an empty page right after Continue passes for nothing.
		await expect(page.locator('[data-entry]').getByRole('button', { name: /Next/ }).first()).toBeVisible();
		await expect.poll(() => running(page), { timeout: 1000 }).toBe(0);
	}
});

test('bao: reduced motion, from the start or switched on midway, shows Bao still on the next island', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await page.goto(SUMMARY);
	await expectWelcome(page);
	expect(await page.evaluate(() => document.getAnimations().length), 'no animation under reduced motion').toBe(0);
	for (const phase of ['hop', 'cross'] as const) {
		await holdIn(page, phase);
		await page.emulateMedia({ reducedMotion: 'reduce' });
		await expectWelcome(page);
		expect(await page.evaluate(() => document.getAnimations().length), `no animation after reduce in the ${phase}`).toBe(0);
	}
});

test('bao: a revisit after the crossing shows Bao on the next island, without moving', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	await page.goto('/gallery/ui/Mascot');
	await page.locator('[data-entry]').waitFor();
	// Read at once and again a moment later, without waiting: a replay would be hopping or crossing by then.
	for (const wait of [0, 500]) {
		await page.waitForTimeout(wait);
		expect(await crossing(page).getAttribute('data-phase'), `after ${wait} ms`).toBe('away');
	}
	await expectWelcome(page);
});

test('bao: with Bao hidden, the result, its status and Continue still work', async ({ page }) => {
	await page.emulateMedia({ reducedMotion: 'no-preference' });
	await page.goto(`${SUMMARY}?character=off`);
	await page.locator('[data-entry]').waitFor();
	await expect(bao(page)).toBeHidden();
	await expect(skip(page)).toBeHidden();
	await expect(page.locator('[data-entry] [data-status]').first()).toBeVisible();
	await expect(page.locator('[data-entry] [data-instruction]')).toBeVisible();
	await next(page).click();
	await expect(page).toHaveURL(/scr-10b/);
});
