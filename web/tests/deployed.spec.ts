import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { expect, test, type Page } from '@playwright/test';
import { blockOtherHosts } from './gallery-checks.ts';
import { firstRun, offlineReady, say } from './offline-fixture.ts';

// The live site at DEPLOY_URL (S2-34; F-047, F-058): it opens over https, works offline and sends the policy headers.
// Only the project deployed runs this file, and it exists only when DEPLOY_URL is set (playwright.config.ts); the job
// verify-deployed of .github/workflows/deploy.yml runs it after each deploy.
const ID = 'lesson-alphabet-1';
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

/** The language choice, as first-open.spec.ts finds it. */
async function expectLanguage(page: Page) {
	await expect(page).toHaveURL(/\/language$/);
	await expect(page.getByRole('heading', { name: say('s01.title') })).toBeVisible();
}

/** The lesson of that ID on its intro, as addresses.spec.ts finds it. */
async function expectLesson(page: Page) {
	await expect(page).toHaveURL(new RegExp(`/lesson/${ID}$`));
	await expect(page.getByText('Filipino Sign Language (FSL) is the national sign language of Filipino Deaf people (RA 11106).')).toBeVisible();
	await expect(page.getByRole('button', { name: 'Start' })).toBeVisible();
}

test('SR-06 deployed: the https address opens', async ({ page }) => {
	const response = await page.goto('/');
	expect(response?.status()).toBe(200);
	// localhost is a secure context too, so the address itself must be https.
	expect(new URL(page.url()).protocol).toBe('https:');
	expect(await page.evaluate(() => window.isSecureContext)).toBe(true);
	await expectLanguage(page);
});

test('SR-06 deployed: plain http moves to https', async ({ request, baseURL }) => {
	const response = await request.get(`http://${new URL(baseURL!).host}/`, { maxRedirects: 0 });
	expect([301, 308]).toContain(response.status());
	expect(response.headers()['location']).toMatch(/^https:\/\//);
});

test('FR-120 deployed: the site opens offline', async ({ page, context }) => {
	// The precache downloads every file of the site over the internet first.
	test.slow();
	await page.goto('/');
	await expectLanguage(page);
	await offlineReady(page);
	await context.setOffline(true);
	await page.reload();
	await expectLanguage(page);
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
});

test('NFR-20 deployed: the response headers hold the policy', async ({ request }) => {
	const headers = (await request.get('/')).headers();
	expect(headers['content-security-policy']).toContain("frame-ancestors 'none'");
	expect(headers['referrer-policy']).toBe('no-referrer');
	expect(headers['x-content-type-options']).toBe('nosniff');
	// The deploy ships the dev build, which asks search engines not to list it (deploy.yml, F-057).
	expect(headers['x-robots-tag']).toContain('noindex');
});

test('NFR-20 deployed: a guest page load makes no request to another address', async ({ page }) => {
	await firstRun(page);
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

test('SR-06 deployed: a cold ID address opens', async ({ page }) => {
	// The first request of a fresh context, with no service worker yet: the host's rule in _redirects answers it.
	const response = await page.goto(`/lesson/${ID}`);
	expect(response?.status()).toBe(200);
	await expectLesson(page);
});

test('NFR-04 deployed: the hand model, the wasm files and the worker script load from the live host', async ({ page, request }) => {
	test.slow();
	const sw = await (await request.get('/service-worker.js')).text();
	const find = (what: string, re: RegExp) => {
		const found = [...new Set([...sw.matchAll(re)].map((m) => `/${m[0]}`))];
		if (!found.length) throw new Error(`the live service worker lists no ${what}`);
		return found;
	};
	const [hand] = find('hand model', /models\/hand_landmarker\.[0-9a-f]{12}\.task/g);
	const wasms = find('wasm file', /models\/wasm\/[^/,`'"\s]+\/[^/,`'"\s]+\.wasm/g);
	const [worker] = find('worker script', /_app\/immutable\/workers\/[^,`'"\s]+\.js/g);

	const model = await request.get(hand);
	expect(model.status()).toBe(200);
	const body = await model.body();
	expect(createHash('sha256').update(body).digest('hex').slice(0, 12)).toBe(/\.([0-9a-f]{12})\.task$/.exec(hand)![1]);
	for (const wasm of wasms) {
		const response = await request.get(wasm);
		expect(response.status(), wasm).toBe(200);
		expect(response.headers()['content-type'], wasm).toBe('application/wasm');
		expect(WebAssembly.validate(new Uint8Array(await response.body())), wasm).toBe(true);
	}

	// The host may join the /* block and the worker block (F-440), and the browser enforces both: so each script-src and
	// connect-src it sends must equal the worker block's, whole directive for whole directive, and at least one must come.
	const script = await request.get(worker);
	expect(script.status()).toBe(200);
	const csp = script.headers()['content-security-policy'] ?? '';
	const headersFile = readFileSync(new URL('../static/_headers', import.meta.url), 'utf8');
	const workerBlock = headersFile.slice(headersFile.indexOf('/_app/immutable/workers/*'));
	console.log(`Result 18b header: ${csp}`);
	const sent = csp.split(/[;,]/).map((d) => d.trim().replace(/\s+/g, ' '));
	for (const name of ['script-src', 'connect-src']) {
		const want = new RegExp(`${name} [^;\\r\\n]+`).exec(workerBlock)![0].trim();
		const got = sent.filter((d) => d.startsWith(`${name} `));
		expect(got.length, `the live worker header sends no ${name}`).toBeGreaterThan(0);
		for (const d of got) expect(d).toBe(want);
	}

	// The worker, the wasm and the model load on the real host, with no camera.
	const violations: string[] = [];
	page.on('console', (m) => {
		if (/Content Security Policy/i.test(m.text())) violations.push(m.text());
	});
	await page.goto('/');
	// No trailing slash: the library adds '/<name>' (tracker-files.ts).
	const wasmDir = wasms[0].slice(0, wasms[0].lastIndexOf('/'));
	const answer = await page.evaluate(
		async ({ worker, hand, wasmDir }) => {
			const seen: string[] = [];
			document.addEventListener('securitypolicyviolation', (e) => seen.push(e.violatedDirective));
			const bytes = new Uint8Array(await (await fetch(hand)).arrayBuffer());
			const w = new Worker(worker, { type: 'module' });
			const type = await new Promise<string>((resolve) => {
				const timer = setTimeout(() => resolve('timeout'), 30_000);
				w.onerror = () => resolve('worker error');
				w.onmessage = ({ data }: MessageEvent<{ type: string; reason?: string }>) => {
					clearTimeout(timer);
					resolve(data.type === 'error' ? `error ${data.reason ?? ''}` : data.type);
				};
				w.postMessage({ type: 'init', wasmDir, hand: bytes });
			});
			w.terminate();
			return { type, seen };
		},
		{ worker, hand, wasmDir }
	);
	expect(answer.type).toBe('ready');
	expect(answer.seen).toEqual([]);
	expect(violations).toEqual([]);
});
