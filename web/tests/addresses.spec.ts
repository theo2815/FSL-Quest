import { expect, test, type BrowserContext, type Page, type Response } from '@playwright/test';
import { existsSync, readFileSync } from 'node:fs';
import { blockOtherHosts } from './gallery-checks.ts';

// An address that carries an ID has no built page of its own: 200.html opens it, online and offline (S2-09, NFR-35).
const ID = 'lesson-alphabet-1';
let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

// The lesson of that ID opens on its intro (S2-10 replaced the placeholder page).
async function expectLesson(page: Page) {
	await expect(page.getByText('Filipino Sign Language (FSL) is the national sign language of Filipino Deaf people (RA 11106).')).toBeVisible();
	await expect(page.getByRole('button', { name: 'Start' })).toBeVisible();
}

test('address: the built site holds a 200.html fallback page', () => {
	expect(existsSync(new URL('../build/200.html', import.meta.url))).toBe(true);
});

test('address: an ID address opens after a reload', async ({ page }) => {
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
	await page.reload();
	await expectLesson(page);
});

test('address: a cold ID address opens with the network off', async ({ page, context }) => {
	await page.goto('/');
	await page.evaluate(() => navigator.serviceWorker.ready);
	await context.setOffline(true);
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
});

test('address: a visit to an ID address makes no request to another host', async ({ page }) => {
	await page.goto(`/lesson/${ID}`);
	await expectLesson(page);
	await page.waitForLoadState('networkidle');
	// afterEach fails the test on any request to another host.
});

// Waits until the service worker controls the page, so the page's fetches go through it.
async function controlled(page: Page) {
	await page.evaluate(async () => {
		await navigator.serviceWorker.ready;
		if (navigator.serviceWorker.controller) return;
		await new Promise((resolve) => navigator.serviceWorker.addEventListener('controllerchange', resolve, { once: true }));
	});
}

// A video is read in parts; a part of a saved file comes from the saved copy (S2-29a, F-051). A script file stands in
// for a video until the first one exists.
test('address: a Range request for a saved file answers 206 with the network off', async ({ page, context }) => {
	await page.goto('/');
	await controlled(page);
	await context.setOffline(true);
	const part = await page.evaluate(async () => {
		const script = performance.getEntriesByType('resource').map((entry) => entry.name).find((name) => name.endsWith('.js'));
		const response = await fetch(script!, { headers: { Range: 'bytes=0-9' } });
		return { status: response.status, range: response.headers.get('content-range'), bytes: (await response.arrayBuffer()).byteLength };
	});
	expect(part.status).toBe(206);
	expect(part.range).toMatch(/^bytes 0-9\//);
	expect(part.bytes).toBe(10);
});

// The page asks how far the offline download is (S2-29b shows it).
test('address: the worker answers an offline-status message with done and total', async ({ page }) => {
	await page.goto('/');
	await controlled(page);
	const reply = await page.evaluate(
		() =>
			new Promise<Record<string, unknown>>((resolve) => {
				navigator.serviceWorker.addEventListener('message', (event) => resolve(event.data as Record<string, unknown>), { once: true });
				navigator.serviceWorker.controller!.postMessage({ type: 'offline-status' });
			})
	);
	expect(reply.type).toBe('offline-progress');
	expect(typeof reply.done).toBe('number');
	expect(typeof reply.total).toBe('number');
	expect(typeof reply.stopped).toBe('boolean');
});

// The host sends the policy from static/_headers; `vite preview` does not, so these tests add it themselves (S2-32, F-058).
// The page's scripts are limited by the <meta> policy SvelteKit writes with their hashes (kit.csp in vite.config.ts).
function headers(): Record<string, string> {
	const block = readFileSync(new URL('../static/_headers', import.meta.url), 'utf8').split(/^\/\*\s*$/m)[1].split(/^\S/m)[0];
	return Object.fromEntries([...block.matchAll(/^\s+([\w-]+):\s*(.+?)\s*$/gm)].map(([, name, value]) => [name, value]));
}

function directives(): Record<string, string[]> {
	const policy = headers()['Content-Security-Policy'] ?? '';
	return Object.fromEntries(policy.split(';').map((d) => d.trim().split(/\s+/)).filter(([name]) => name).map(([name, ...sources]) => [name, sources]));
}

// Every own-address response gets the header, as the host's `/*` block sends it: the service worker's own fetches too, so
// the pages it saves carry the header offline. Then the page collects the violations it raises.
async function sendPolicy(context: BrowserContext, baseURL: string) {
	const added = headers();
	const own = new URL(baseURL).host;
	await context.route('**/*', async (route) => {
		if (new URL(route.request().url()).host !== own) return route.fallback();
		const response = await route.fetch();
		await route.fulfill({ response, headers: { ...response.headers(), ...added } });
	});
	await context.addInitScript(() => {
		const seen: { directive: string; blocked: string }[] = ((window as unknown as { cspSeen: unknown }).cspSeen = []);
		document.addEventListener('securitypolicyviolation', (e) => seen.push({ directive: e.effectiveDirective, blocked: e.blockedURI }));
	});
}

// A page checked against the header must have been sent it, whether by the network or by the service worker.
const sent = (response: Response | null, what: string) =>
	expect(response?.headers()['content-security-policy'], `the header reached ${what}`).toBe(headers()['Content-Security-Policy']);

const violations = (page: Page) => page.evaluate(() => (window as unknown as { cspSeen: { directive: string; blocked: string }[] }).cspSeen);

test('NFR-20 csp: the headers file holds the policy', () => {
	const policy = directives();
	const named = ['connect-src', 'img-src', 'media-src', 'font-src', 'style-src', 'style-src-attr', 'worker-src', 'manifest-src', 'object-src', 'base-uri', 'form-action', 'frame-src', 'frame-ancestors'];
	expect(Object.keys(policy)).toEqual(expect.arrayContaining(named));
	expect(policy['connect-src']).toEqual(["'self'"]);
	expect(policy['frame-src']).toEqual(["'none'"]);
	expect(policy['style-src'], 'inline style attributes only, never a <style> element').toEqual(["'self'"]);
	expect(policy['frame-ancestors']).toEqual(["'none'"]);
	expect(policy['object-src']).toEqual(["'none'"]);
	expect(policy['base-uri']).toEqual(["'self'"]);
	// No reporting address: a report would send data out.
	expect(Object.keys(policy)).not.toContain('report-uri');
	expect(Object.keys(policy)).not.toContain('report-to');
	// Only keywords and data: images; so no *, no http:, no host name. unsafe-eval is a keyword, so it is named.
	const sources = Object.values(policy).flat();
	expect(sources.filter((s) => !/^'[a-z-]+'$/.test(s) && s !== 'data:'), 'a * , a scheme or a host').toEqual([]);
	expect(sources).not.toContain("'unsafe-eval'");
	expect(headers()['Referrer-Policy']).toBe('no-referrer');
	expect(headers()['X-Content-Type-Options']).toBe('nosniff');
});

test('NFR-20 csp: the page cannot be framed', () => {
	// A <meta> policy ignores frame-ancestors, so only the header can carry it.
	expect(directives()['frame-ancestors']).toEqual(["'none'"]);
});

test('NFR-20 csp: a guest page load raises no violation', async ({ page, context, baseURL }) => {
	await sendPolicy(context, baseURL!);
	sent(await page.goto('/'), '/');
	await controlled(page);
	await page.waitForLoadState('networkidle');
	expect(await violations(page), '/').toEqual([]);
	sent(await page.goto(`/lesson/${ID}`), 'the fallback page');
	await expectLesson(page);
	await page.waitForLoadState('networkidle');
	expect(await violations(page), 'the fallback page').toEqual([]);
	await context.setOffline(true);
	sent(await page.reload(), 'the offline reload');
	await expectLesson(page);
	expect(await violations(page), 'offline reload').toEqual([]);
});

test('FR-42 csp: a script from another address is refused', async ({ page, context, baseURL }) => {
	await sendPolicy(context, baseURL!);
	let reached = 0;
	await context.route('https://example.com/**', (route) => (reached++, route.abort('blockedbyclient')));
	await page.goto('/');
	await page.evaluate(() => {
		const script = document.createElement('script');
		script.src = 'https://example.com/x.js';
		document.head.append(script);
		new Image().src = 'https://example.com/x.png';
		void fetch('https://example.com/').catch(() => undefined);
	});
	await expect
		.poll(async () => (await violations(page)).map((v) => `${v.directive} ${new URL(v.blocked).host}`).sort())
		.toEqual(['connect-src example.com', 'img-src example.com', 'script-src-elem example.com']);
	expect(reached, 'requests that got past the policy').toBe(0);
	// Chrome announces the script and the image before it refuses them; the route above proves none went out.
	otherHosts.splice(0, Infinity, ...otherHosts.filter((url) => new URL(url).host !== 'example.com'));
});
