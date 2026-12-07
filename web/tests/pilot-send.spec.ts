import { randomUUID } from 'node:crypto';
import { expect, openLesson, test } from './app-fixture.ts';
import { answerAll, button, firstRun, result, say } from './offline-fixture.ts';

// Website pilot slice (S4-03; F-304, F-318, NFR-20): lazy client, test-only login, one result sent to local Supabase.
type BestRow = {
	quiz: number;
	stars: number;
	points: number;
	completed: boolean;
	quizPassed: boolean;
	signCheckPassed: boolean;
	passedAt: string | null;
};

type PilotHook = {
	login(email: string, password: string): Promise<string>;
	send(): Promise<'sent' | 'empty' | 'failed'>;
	pending(): Promise<number>;
	local(id: string): Promise<BestRow | undefined>;
};

function needEnv(name: string): string {
	const value = (process.env[name] ?? '').trim();
	if (!value) throw new Error(`missing required environment variable ${name}`);
	return value;
}

test('pilot: a test-login user finishes Lesson 1 and the server holds the best row', async ({ page }) => {
	const url = (process.env.FSLQ_SUPABASE_URL ?? '').trim() || 'http://127.0.0.1:54321';
	needEnv('FSLQ_SUPABASE_KEY');
	const serviceKey = needEnv('FSLQ_SERVICE_KEY');
	const supabaseHost = new URL(url).host;

	const requests: string[] = [];
	page.on('request', (req) => requests.push(req.url()));

	await firstRun(page);
	await page.waitForFunction(() => Boolean((window as unknown as { __fslq?: PilotHook }).__fslq));

	// Before tapping login, a guest must make no request to the Supabase host (NFR-20).
	expect(requests.filter((u) => new URL(u).host === supabaseHost)).toEqual([]);

	const email = `pilot-${Date.now()}@example.test`;
	const password = randomUUID();
	const uid = await page.evaluate(
		({ e, p }) => (window as unknown as { __fslq: PilotHook }).__fslq.login(e, p),
		{ e: email, p: password }
	);
	expect(uid).toMatch(/^[0-9a-f-]{36}$/i);

	await openLesson(page, 'lesson-alphabet-1');
	await button(page, 'btn.start').click();
	for (let n = 1; n <= 5; n++) {
		await expect(page.getByText(say('s12a.count', { n, total: 5 }))).toBeVisible();
		await button(page, 'btn.next').click();
	}
	await answerAll(page, result(page));

	await expect
		.poll(() => page.evaluate(() => (window as unknown as { __fslq: PilotHook }).__fslq.pending()))
		.toBe(1);

	const firstSend = await page.evaluate(() => (window as unknown as { __fslq: PilotHook }).__fslq.send());
	expect(firstSend).toBe('sent');
	expect(await page.evaluate(() => (window as unknown as { __fslq: PilotHook }).__fslq.pending())).toBe(0);

	const secondSend = await page.evaluate(() => (window as unknown as { __fslq: PilotHook }).__fslq.send());
	expect(secondSend).toBe('empty');

	const localBest = await page.evaluate(() => (window as unknown as { __fslq: PilotHook }).__fslq.local('lesson-alphabet-1'));
	expect(localBest).toBeDefined();

	const res = await fetch(`${url}/rest/v1/progress_best?user_id=eq.${encodeURIComponent(uid)}&select=*`, {
		headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}` }
	});
	expect(res.status).toBe(200);
	const rows = (await res.json()) as Array<Record<string, unknown>>;
	expect(rows).toHaveLength(1);
	expect(rows[0]).toMatchObject({
		id: 'lesson-alphabet-1',
		kind: 'lesson',
		quiz: localBest!.quiz,
		stars: localBest!.stars,
		points: localBest!.points,
		completed: localBest!.completed,
		quiz_passed: localBest!.quizPassed,
		sign_check_passed: localBest!.signCheckPassed
	});
});

test('pilot: the public key alone is refused by the function', async () => {
	const url = (process.env.FSLQ_SUPABASE_URL ?? '').trim() || 'http://127.0.0.1:54321';
	const key = needEnv('FSLQ_SUPABASE_KEY');
	const res = await fetch(`${url}/rest/v1/rpc/sync_progress`, {
		method: 'POST',
		headers: { apikey: key, 'content-type': 'application/json' },
		body: JSON.stringify({ build: 1, items: [] })
	});
	expect([401, 403]).toContain(res.status);
});
