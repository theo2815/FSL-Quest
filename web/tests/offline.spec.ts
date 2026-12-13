import type { BrowserContext, Page } from '@playwright/test';
import actions from './offline-actions.json' with { type: 'json' };
import { expect, openLesson, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { answerAll, best, button, firstRun, offlineReady, result, say } from './offline-fixture.ts';

// SR-16 and NFR-46 (S2-29b): each action the SR-16 table marks "No" works with no network once the site is saved, and
// a whole guest run works while our own server cannot be reached. The actions are read from offline-actions.json.
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** Starts Lesson 1 and taps through its five learn cards to the first quiz item. */
async function learn(page: Page) {
	await openLesson(page, 'lesson-alphabet-1');
	await button(page, 'btn.start').click();
	for (let n = 1; n <= 5; n++) {
		await expect(page.getByText(say('s12a.count', { n, total: 5 }))).toBeVisible();
		await button(page, 'btn.next').click();
	}
	await expect(page.getByText(say('s13.ins')).or(page.getByText(say('s14.ins'))).first()).toBeVisible();
}

async function play(page: Page, path: string) {
	await page.goto(path);
	await button(page, 'btn.start').click();
	await answerAll(page, result(page));
}

const DO: Record<string, { seed?: object; run(page: Page): Promise<void> }> = {
	'a lesson': { run: learn },
	'the quiz': {
		run: async (page) => {
			await learn(page);
			await answerAll(page, result(page));
		}
	},
	'a Challenge': { run: (page) => play(page, '/challenge/challenge-alphabet-1') },
	'a Final Quest': { run: (page) => play(page, '/final-quest/final-alphabet') },
	practice: {
		seed: { best: best('lesson-alphabet-1') },
		run: async (page) => {
			await page.goto('/practice/shuffle');
			await answerAll(page, page.getByRole('heading', { name: say('s37.done') }));
		}
	},
	'the Progress screen': {
		seed: { best: best('lesson-alphabet-1') },
		run: async (page) => {
			await page.goto('/progress');
			await expect(page.getByText(say('chip.offline')).first()).toBeVisible();
			await expect(page.getByText(say('nav.progress')).first()).toBeVisible();
		}
	},
	'changing the text language': {
		run: async (page) => {
			await page.goto('/settings');
			await page.getByRole('radio', { name: say('lang.ceb') }).check();
			await expect(page.locator('html')).toHaveAttribute('lang', 'ceb');
			await expect(page.getByText(say('s38.ins', {}, 'ceb'))).toBeVisible();
		}
	}
};

/** Opens the site, picks a language, waits for the offline download, then cuts the network and reloads. */
async function goOffline(page: Page, context: BrowserContext, rows?: object) {
	await firstRun(page);
	await offlineReady(page); // before seed's page loads (offlineReady says why)
	if (rows) await seed(page, rows);
	await context.setOffline(true);
	await page.reload();
}

for (const action of actions.actions) {
	test(`sr16: SR-16 ${action} works with no network`, async ({ page, context }) => {
		// A whole quiz, Challenge or Final Quest is many taps; a busy laptop can pass the default 30 s.
		test.slow();
		const a = DO[action];
		expect(a, `offline-actions.json names "${action}", which this file cannot do`).toBeDefined();
		await goOffline(page, context, a.seed);
		await a.run(page);
	});
}

test('nfr46: FR-120 NFR-46 a whole guest run, lesson to Final Quest, works while our server cannot be reached', async ({ page, context, baseURL }) => {
	test.slow();
	await firstRun(page);
	await offlineReady(page);
	// The network is there, our server is not: every request to it fails, so only the saved copy can answer.
	await context.route((url) => url.origin === new URL(baseURL!).origin, (route) => route.abort('connectionrefused'));
	await page.reload();
	await learn(page);
	await answerAll(page, result(page));
	await play(page, '/challenge/challenge-alphabet-1');
	await play(page, '/final-quest/final-alphabet');
	await expect(page.getByText(say('s31b.ins'))).toBeVisible(); // its 5 camera items skipped: 15 of 20 does not pass (FR-38)
});
