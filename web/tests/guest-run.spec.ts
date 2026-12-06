import { readFileSync } from 'node:fs';
import { expect, openLesson, seed, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';
import { answerAll, best, button, firstRun, result, say } from './offline-fixture.ts';

// S2's security line (design § 9; NFR-20; S2-35): a whole guest run, from the language choice to Settings, makes no
// request except to our own address, under the policy the host sends (web/static/_headers, S2-32).
const policy = readFileSync(new URL('../static/_headers', import.meta.url), 'utf8')
	.split(/^\/\*\s*$/m)[1]
	.match(/^\s+Content-Security-Policy:\s*(.+?)\s*$/m)![1];

test('NFR-20 guest: a whole guest run makes no request except our own address', async ({ page, context, baseURL }) => {
	test.slow(); // a lesson, a Challenge and a Final Quest are many taps
	const otherHosts = await blockOtherHosts(context, baseURL!);
	// Added after blockOtherHosts, so it is asked first: our own responses get the policy as the host's `/*` block sends
	// it (the service worker's own fetches too, so the pages it saves carry it offline); others fall back to be stopped.
	const own = new URL(baseURL!).host;
	await context.route('**/*', async (route) => {
		if (new URL(route.request().url()).host !== own) return route.fallback();
		const r = await route.fetch();
		await route.fulfill({ response: r, headers: { ...r.headers(), 'content-security-policy': policy } });
	});
	// Kept outside the page, so a navigation does not lose them.
	const violations: string[] = [];
	await context.exposeFunction('cspSeen', (v: string) => void violations.push(v));
	await context.addInitScript(() =>
		document.addEventListener('securitypolicyviolation', (e) => (window as unknown as { cspSeen(v: string): void }).cspSeen(`${e.effectiveDirective} ${e.blockedURI}`))
	);

	await firstRun(page); // the language choice, Welcome, guest, Home
	await openLesson(page, 'lesson-alphabet-1');
	await button(page, 'btn.start').click();
	for (let n = 1; n <= 5; n++) {
		await expect(page.getByText(say('s12a.count', { n, total: 5 }))).toBeVisible();
		await button(page, 'btn.next').click();
	}
	await answerAll(page, result(page)); // Lesson 1 to its result
	// The rest of the topic's lessons passed, so its Challenge is next.
	await seed(page, { best: ['lesson-alphabet-2', 'lesson-alphabet-3'].map(best) });
	for (const path of ['/challenge/challenge-alphabet-1', '/final-quest/final-alphabet']) {
		await page.goto(path);
		await button(page, 'btn.start').click();
		await answerAll(page, result(page));
	}
	await page.goto('/practice/shuffle');
	await answerAll(page, page.getByRole('heading', { name: say('s37.done') }));
	await page.goto('/progress');
	await expect(page.getByText(say('nav.progress')).first()).toBeVisible();
	await page.goto('/settings');
	await expect(page.getByText(say('s38.ins'))).toBeVisible();
	await page.waitForLoadState('networkidle'); // a request sent just after the last step is seen too

	expect(otherHosts, 'requests to another address').toEqual([]);
	expect(violations, 'policy violations').toEqual([]);
});
