// What install.spec.ts and offline.spec.ts share (S2-29b): the words, a first run, the wait for the offline download,
// and a quiz played by reading the stand-in boxes. A dev build switches the website's camera letters on (S3-31aw), and
// these builds have no camera, so every camera step met gets "Skip for now" (FR-45).
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import account from '../../shared/text/account.json' with { type: 'json' };
import common from '../../shared/text/common.json' with { type: 'json' };
import home from '../../shared/text/home.json' with { type: 'json' };
import onboarding from '../../shared/text/onboarding.json' with { type: 'json' };
import practice from '../../shared/text/practice.json' with { type: 'json' };
import progress from '../../shared/text/progress.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import settings from '../../shared/text/settings.json' with { type: 'json' };
import { expect } from './app-fixture.ts';

type Lang = 'en' | 'fil' | 'ceb';
const TEXT = { ...account, ...common, ...home, ...onboarding, ...practice, ...progress, ...session, ...settings } as Record<string, Record<Lang, string>>;
export const say = (key: string, slots: Record<string, string | number> = {}, lang: Lang = 'en') =>
	TEXT[key][lang].replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));
export const button = (page: Page, key: string) => page.getByRole('button', { name: say(key), exact: true });
export const NOW = '2026-12-06T09:00:00.000Z';
export const best = (id: string) => ({ id, quiz: 4, stars: 2, points: 40, completed: true, quizPassed: true, signCheckPassed: false, passedAt: NOW });

/** A fresh visit: the language choice (English), welcome, guest, Home. */
export async function firstRun(page: Page) {
	await page.goto('/');
	await page.getByRole('button', { name: new RegExp(`^${say('lang.en')}`) }).click();
	await button(page, 's02.guest').click();
	await expect(page).toHaveURL(/\/home$/);
}

/** Waits until our service worker controls the page and reports every file saved (done equals total). Call it on the
 *  first-run page, before any other page load: a page that starts loading while the worker installs and is still
 *  loading when the worker claims its pages is never controlled, so this would never ask. */
export const offlineReady = (page: Page) =>
	page.evaluate(
		() =>
			new Promise<void>((done) => {
				const sw = navigator.serviceWorker;
				const ask = () => sw.controller?.postMessage({ type: 'offline-status' });
				sw.addEventListener('message', (e: MessageEvent<{ type?: string; done?: number; total?: number; stopped?: boolean }>) => {
					if (e.data.type === 'offline-progress' && e.data.done === e.data.total && !e.data.stopped) done();
				});
				sw.addEventListener('controllerchange', ask);
				void sw.ready.then(ask);
			})
	);

type SignFile = { meaning: { en: string }; media?: { photo?: string; quizPhoto?: string } };
const SIGNS_DIR = join(import.meta.dirname, '../../shared/content/signs');
const PHOTO_SIGNS = new Map<string, string>();
for (const file of readdirSync(SIGNS_DIR)) {
	if (!file.endsWith('.json')) continue;
	const sign = JSON.parse(readFileSync(join(SIGNS_DIR, file), 'utf8')) as SignFile;
	for (const p of [sign.media?.quizPhoto, sign.media?.photo]) {
		if (p) PHOTO_SIGNS.set(p.startsWith('/') ? p : `/${p}`, sign.meaning.en);
	}
}
const SIGNER = 'img.signer-photo, .signer[role=img]';

/** The sign a quiz box shows: photo `src` mapped via `shared/content/signs/*.json`, or stand-in `aria-label` fallback. */
const signOf = (box: string) => box.slice(say('s13.standin', { sign: '' }).length);
const signFromAttrs = (src: string | null, label: string | null) =>
	src ? PHOTO_SIGNS.get(src)! : signOf(label!);

/** Answers every item on screen right, tapping Next after each, and skips every camera step, until `end` shows. */
export async function answerAll(page: Page, end: ReturnType<Page['getByText']>) {
	const next = button(page, 'btn.next');
	const isPick = page.getByText(say('s13.ins'));
	const isMatch = page.getByText(say('s14.ins'));
	const skip = page.getByRole('button', { name: say('btn.skip') }); // its name goes on: "Counts as not passed"
	for (;;) {
		await expect(isPick.or(isMatch).or(skip).or(end).first()).toBeVisible();
		if (await end.first().isVisible()) return;
		if (await skip.isVisible()) {
			await skip.click({ timeout: 1000 }).catch(() => undefined); // a skip may move on before this tap lands: look again
			continue;
		}
		if (!(await isPick.or(isMatch).first().isVisible())) continue; // the camera step moved on to another screen
		if (await isMatch.isVisible()) {
			const tiles = page.locator('li > button').filter({ has: page.locator(SIGNER) });
			const attrs = await tiles.locator(SIGNER).evaluateAll((els) =>
				els.map((e) => ({ src: e.getAttribute('src'), label: e.getAttribute('aria-label') }))
			);
			const signs = attrs.map(({ src, label }) => signFromAttrs(src, label));
			for (let k = 0; k < signs.length; k++) {
				await tiles.nth(k).click();
				await page.getByRole('button', { name: signs[k], exact: true }).click();
			}
		} else {
			const box = page.locator(SIGNER).first();
			const [src, label] = await Promise.all([box.getAttribute('src'), box.getAttribute('aria-label')]);
			await page.getByRole('button', { name: signFromAttrs(src, label), exact: true }).click();
		}
		await next.click();
		await expect(next).toHaveCount(0); // the next item or the end has no Next until it is answered
	}
}

/** The result screens of a lesson quiz (with a camera step next, or none), a Challenge and a Final Quest. */
export const result = (page: Page) =>
	page.getByText(say('s15b.ins')).or(page.getByText(say('s15c.ins'))).or(page.getByText(say('s24.ins'))).or(page.getByText(say('s28c.ins'))).or(page.getByText(say('s31a.ins'))).or(page.getByText(say('s31b.ins')));
