import type { BrowserContext, Page } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { headersFor } from './headers-policy.ts';

// The host sends the policy from static/_headers; `vite preview` does not, so the tests add it themselves (S2-32, F-058).
const headersText = readFileSync(new URL('../static/_headers', import.meta.url), 'utf8');

// Every own-address response gets the headers matching its request path from static/_headers (S2-32, S3-07a, F-289):
// the service worker's own fetches too, so the pages it saves carry the header offline. Then the page collects violations.
export async function sendPolicy(context: BrowserContext, baseURL: string) {
	const own = new URL(baseURL).host;
	await context.route('**/*', async (route) => {
		const url = new URL(route.request().url());
		if (url.host !== own) return route.fallback();
		try {
			const response = await route.fetch();
			await route.fulfill({ response, headers: { ...response.headers(), ...headersFor(headersText, url.pathname) } });
		} catch (e) {
			// A request cut short (the page closed, or went offline while the service worker still downloads) has no answer to fix.
			if (['Test ended', 'has been closed', 'has been disposed'].some((cut) => String(e).includes(cut))) return;
			throw e;
		}
	});
	await context.addInitScript(() => {
		const seen: { directive: string; blocked: string }[] = ((window as unknown as { cspSeen: unknown }).cspSeen = []);
		document.addEventListener('securitypolicyviolation', (e) => seen.push({ directive: e.effectiveDirective, blocked: e.blockedURI }));
	});
}

export const violations = (page: Page) => page.evaluate(() => (window as unknown as { cspSeen: { directive: string; blocked: string }[] }).cspSeen);
