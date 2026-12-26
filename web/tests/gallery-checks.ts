// The checks that run on every gallery entry (UI build plan § Checks a machine runs; UB-05).
// Each check returns the problems it found: an empty list is a pass. tests/gallery.spec.ts runs them on every entry
// in the 3 languages, and proves each one on the fixtures (tests/fixtures/: Good passes all, Bad fails each).
import AxeBuilder from '@axe-core/playwright';
import type { BrowserContext, Page } from '@playwright/test';
import { globSync, readFileSync } from 'node:fs';
// A relative path: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import common from '../../shared/text/common.json' with { type: 'json' };

declare global {
	interface Window {
		__heard: string[];
		/** The opening tag of an element, to name it in a problem. */
		__tag: (el: Element) => string;
	}
}

export const LANGS = ['en', 'fil', 'ceb'] as const;
export type Lang = (typeof LANGS)[number];
export const CHECKS = ['accessibility', 'overflow', 'targets', 'status', 'skip', 'no-character', 'sound', 'motion'] as const;
export type Check = (typeof CHECKS)[number];
export type Entry = { path: string; kind: 'ui' | 'screen' | 'fixture' };

const WEB = new URL('..', import.meta.url);
const WIDTHS = [320, 360, 768, 1366, 1920];
const HEIGHT = 800;

/** The entries the gallery shows, read from the same file names as src/routes/gallery/entries.ts. */
export function galleryEntries(): Entry[] {
	const name = (f: string) => f.replace(/^.*[/\\]|\.gallery\.svelte$/g, '');
	const files = (pattern: string) => globSync(pattern, { cwd: WEB }).sort();
	// The study wall (vite-plugins/study-only.ts) stubs these samples outside FSLQ_BUILD=study, so the gallery has none.
	const study = process.env.FSLQ_BUILD === 'study';
	const shown = (f: string) => study || !/features[/\\](accuracytest|recorder)[/\\]/.test(f);
	return [
		...files('src/lib/ui/*.gallery.svelte').map((f): Entry => ({ path: `ui/${name(f)}`, kind: 'ui' })),
		...files('src/lib/features/**/*.samples.ts').filter(shown).flatMap((f) =>
			[...readFileSync(new URL(f.replaceAll('\\', '/'), WEB), 'utf-8').matchAll(/\bmockup:\s*['"]([^'"]+)['"]/g)].map(
				(m): Entry => ({ path: `screen/${m[1]}`, kind: 'screen' })
			)
		)
	];
}

export const FIXTURES = { good: { path: 'fixture/Good', kind: 'fixture' }, bad: { path: 'fixture/Bad', kind: 'fixture' } } as const;

/** other hosts: every request must go to the app's own host or a host in `allow` (NFR-20; S4 allows Supabase's).
 *  Each one is listed, and the list is checked after. The route stops it before it leaves, except a request the
 *  service worker answers: the route never sees that one (S2-10b), so it is listed from the request event. */
export async function blockOtherHosts(context: BrowserContext, baseURL: string, allow: string[] = []): Promise<string[]> {
	const otherHosts: string[] = [];
	const own = new URL(baseURL).host;
	const ok = (url: string) => [own, ...allow].includes(new URL(url).host);
	context.on('request', (r) => void (ok(r.url()) || otherHosts.push(r.url())));
	await context.route('**/*', (route) => (ok(route.request().url()) ? route.continue() : route.abort('blockedbyclient')));
	return otherHosts;
}

/** own-address bodies: a camera step sends nothing out, not even to the app's own host (FR-42, F-278). The sibling
 *  of `blockOtherHosts`, which stays the check for other hosts. A request to the own host is listed as
 *  `<METHOD> <url>` when its method is not GET or HEAD, when it carries a body, or when its address carries a query
 *  (data can ride in one; the app's own requests have none); a WebSocket of any page of the context is listed as
 *  `websocket <url>` the moment it is made. It cannot see a request answered inside the page without a network call,
 *  WebRTC traffic (a peer connection is not a Playwright request), a WebSocket opened by a worker or the service
 *  worker (the event is per page), or the frames of an open WebSocket after its first event. WebRTC and WebSocket are
 *  refused at the source by the lint bans inside `src/lib/signcheck/` (S3-07b, F-277); a page's WebSocket is listed
 *  here as soon as it opens. */
export function watchOwnBodies(context: BrowserContext, baseURL: string): Promise<string[]> {
	const sent: string[] = [];
	const own = new URL(baseURL).host;
	context.on('request', (r) => {
		const sends = !['GET', 'HEAD'].includes(r.method()) || r.postDataBuffer() !== null || new URL(r.url()).search !== '';
		if (new URL(r.url()).host === own && sends) sent.push(`${r.method()} ${r.url()}`);
	});
	const watch = (page: Page) => page.on('websocket', (ws) => sent.push(`websocket ${ws.url()}`));
	context.pages().forEach(watch);
	context.on('page', watch);
	return Promise.resolve(sent);
}

async function open(page: Page, entry: Entry, lang: Lang, character: 'on' | 'off' = 'on') {
	await page.goto(`/gallery/${entry.path}?lang=${lang}&character=${character}`);
	// Attached, not visible: a sheet screen (SCR-07) holds only a modal dialog in the top layer, so its entry has no box.
	// The entry is drawn only once its screen has loaded.
	await page.locator('[data-entry]').waitFor({ state: 'attached' });
	await page.evaluate(() => document.fonts.ready);
}

async function accessibility(page: Page) {
	const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
	return violations.map((v) => `${v.id}: ${v.help} (${v.nodes.slice(0, 3).map((n) => n.target.join(' ')).join(', ')})`);
}

// Sideways scroll, or text cut off, at every width and at 200% text (NFR-25).
async function overflow(page: Page) {
	const found: string[] = [];
	for (const [width, text] of [...WIDTHS.map((w) => [w, 1]), [320, 2]]) {
		await page.setViewportSize({ width, height: HEIGHT });
		const bigger = text === 2 ? await page.addStyleTag({ content: 'html { font-size: 200% !important }' }) : null;
		const where = text === 2 ? `${width} px at 200% text` : `${width} px`;
		const cut = await page.evaluate(() => {
			const out: string[] = [];
			const doc = document.documentElement;
			if (doc.scrollWidth > doc.clientWidth + 1) out.push(`the page scrolls sideways (${doc.scrollWidth} px wide)`);
			for (const el of document.querySelectorAll('[data-entry] *')) {
				if (el.clientWidth <= 1) continue; // a visually hidden element
				const s = getComputedStyle(el);
				const wide = el.scrollWidth > el.clientWidth + 1;
				const clipsX = s.overflowX !== 'visible' && wide;
				const clipsY = ['hidden', 'clip'].includes(s.overflowY) && el.scrollHeight > el.clientHeight + 1;
				if (clipsX || clipsY || (s.textOverflow === 'ellipsis' && wide)) out.push(`cut off or scrolls: ${window.__tag(el)}`);
			}
			return out;
		});
		found.push(...cut.map((c) => `${where}: ${c}`));
		await bigger?.evaluate((node) => (node as Element).remove());
	}
	return found;
}

// Every control is at least 48 by 48 at 360 px (NFR-27). A control inside its label counts the label's box.
async function targets(page: Page) {
	await page.setViewportSize({ width: 360, height: HEIGHT });
	return page.evaluate(() => {
		const controls = 'a[href], button, input:not([type=hidden]), select, textarea, summary, [role=button], [role=link], [role=checkbox], [role=radio], [role=switch], [role=tab], [role=option], [role=slider], [tabindex]:not([tabindex="-1"])';
		return [...document.querySelectorAll(`[data-entry] :is(${controls})`)].flatMap((el) => {
			const own = el.getBoundingClientRect();
			if (!own.width && !own.height) return []; // not shown
			const label = (el as HTMLInputElement).labels?.[0]?.getBoundingClientRect();
			const w = Math.max(own.width, label?.width ?? 0);
			const h = Math.max(own.height, label?.height ?? 0);
			return w + 0.5 < 48 || h + 0.5 < 48 ? [`${window.__tag(el)} is ${Math.round(w)} by ${Math.round(h)} px`] : [];
		});
	});
}

// A state is shown with an icon and with words, so it reads without colour (NFR-26).
async function status(page: Page) {
	return page.evaluate(() => {
		return [...document.querySelectorAll('[data-entry] [data-status]')].flatMap((el) => {
			if (!el.getClientRects().length) return [];
			return [
				...(el.querySelector('svg') ? [] : [`${window.__tag(el)} has no icon`]),
				...(/\p{L}/u.test((el as HTMLElement).innerText) ? [] : [`${window.__tag(el)} has no words`])
			];
		});
	});
}

// Every camera step shows a working "Skip for now", in the page's language, with no off state (FR-45, NFR-28).
async function skip(page: Page, lang: Lang) {
	const found: string[] = [];
	const steps = page.locator('[data-entry] [data-camera-step]');
	for (let i = 0; i < (await steps.count()); i++) {
		const button = steps.nth(i).locator('[data-skip]').first();
		const which = `camera step ${i + 1}`;
		if (!(await button.count())) found.push(`${which} has no "Skip for now"`);
		else if (!(await button.isVisible())) found.push(`${which}: "Skip for now" is not visible`);
		else if (!(await button.isEnabled()) || (await button.getAttribute('aria-disabled')) === 'true') found.push(`${which}: "Skip for now" is off`);
		else if (!(await button.innerText()).includes(common['btn.skip'][lang])) found.push(`${which}: the skip button does not say "${common['btn.skip'][lang]}"`);
		else await button.click({ trial: true, timeout: 2000 }).catch(() => found.push(`${which}: "Skip for now" cannot be tapped`));
	}
	return found;
}

// With the character hidden, an instruction is still in view (NFR-23). For every screen, and every entry with a
// character or an instruction. Opens the entry again with the gallery's character switch off.
async function noCharacter(page: Page, entry: Entry, lang: Lang) {
	const applies = entry.kind === 'screen' || (await page.locator('[data-entry] :is([data-mascot], [data-instruction])').count()) > 0;
	if (!applies) return [];
	await open(page, entry, lang, 'off');
	const shown = await page.locator('[data-entry] [data-instruction]').filter({ visible: true }).count();
	return shown ? [] : ['no instruction is in view with the character hidden'];
}

// No sound is played or needed (NFR-23): no audio element, no video with sound on, nothing played.
async function sound(page: Page) {
	return page.evaluate(() => [
		...window.__heard,
		...[...document.querySelectorAll('[data-entry] audio')].map(() => 'an audio element'),
		...[...document.querySelectorAll('[data-entry] video')].filter((v) => !(v as HTMLVideoElement).muted).map(() => 'a video with sound on')
	]);
}

// Under reduced motion nothing still moves (FR-135). shortcut: sees CSS and Web Animations only, not motion drawn by a
// script frame by frame; add a check when a piece draws motion in a script.
async function motion(page: Page) {
	await page.waitForTimeout(300);
	return page.evaluate(() => {
		return document
			.getAnimations()
			.filter((a) => a.playState === 'running')
			.map((a) => {
				const target = (a.effect as KeyframeEffect | null)?.target;
				return `${(a as CSSAnimation).animationName ?? 'an animation'} still moves on ${target ? window.__tag(target) : 'the page'}`;
			});
	});
}

/** Where each screen of a phone picture starts (AF-2, the audit's pattern 22). A full-page picture draws the tab bar
 *  pinned to the bottom across the middle of the page, so a long page is taken one screen at a time, as a phone
 *  shows it, and each screen starts where the bar covered the one before. An open sheet holds the page still and
 *  scrolls inside itself, so then the screens step through the sheet. */
export async function phoneScreens(page: Page): Promise<number[]> {
	return page.evaluate(async () => {
		// A picture has no height until it has loaded, so a page measured before that comes out too short.
		await document.fonts.ready;
		await Promise.all([...document.images].map((img) => img.decode().catch(() => undefined)));
		const sheet = document.querySelector('dialog:modal');
		const box = sheet ?? document.documentElement;
		box.scrollTo({ top: 0, behavior: 'instant' });
		const screen = sheet ? sheet.clientHeight : innerHeight;
		const end = box.scrollHeight - screen;
		if (end <= 0) return [0];
		// shortcut: only bars pinned to the bottom of the page are measured; measure the top too if a top bar is ever pinned.
		const pinned = sheet
			? []
			: [...document.querySelectorAll('body *')]
					.filter((el) => ['fixed', 'sticky'].includes(getComputedStyle(el).position))
					.map((el) => el.getBoundingClientRect())
					.filter((r) => r.height && r.bottom >= innerHeight - 1 && r.top > innerHeight / 2);
		// 40 px repeat at each seam, so a line cut by the seam is whole on one of the two screens.
		const step = Math.floor(Math.min(screen, ...pinned.map((r) => r.top))) - 40;
		const tops: number[] = [];
		for (let top = 0; top < end; top += step) tops.push(top);
		return [...tops, end];
	});
}

/** Pictures for the review folder, when REVIEW=<task> is set: 360 and 1366 px in English, 360 px in the others,
 *  and a grey one at 360 px in English (a state must read without colour). A long phone picture comes in screens:
 *  <name>-360.png, then <name>-360-2.png and on. */
async function pictures(page: Page, entry: Entry, lang: Lang) {
	const task = process.env.REVIEW;
	if (!task) return;
	const file = (suffix: string) => `../review/${task}/web/${entry.path.replace('/', '-')}-${lang}-${suffix}.png`;
	const phone = async (suffix: string) => {
		await page.setViewportSize({ width: 360, height: HEIGHT });
		for (const [i, top] of (await phoneScreens(page)).entries()) {
			await page.evaluate((y) => (document.querySelector('dialog:modal') ?? document.documentElement).scrollTo({ top: y, behavior: 'instant' }), top);
			await page.screenshot({ path: file(i ? `${suffix}-${i + 1}` : suffix) });
		}
	};
	await phone('360');
	if (lang !== 'en') return;
	await page.setViewportSize({ width: 1366, height: HEIGHT });
	await page.screenshot({ path: file('1366'), fullPage: true });
	// An open sheet is a modal dialog in the top layer, which the filter on html does not reach.
	const grey = await page.addStyleTag({ content: 'html, dialog, ::backdrop { filter: grayscale(1) }' });
	await phone('360-grey');
	await grey.evaluate((node) => (node as Element).remove());
}

/** The look checks on a page of the app that is no gallery entry: `box` (a CSS selector) stands in for the entry. */
export async function lookProblems(page: Page, box: string): Promise<string[]> {
	await page.evaluate((box) => {
		window.__tag = (el) => el.outerHTML.slice(0, el.outerHTML.indexOf('>') + 1).slice(0, 120);
		document.querySelector(box)!.setAttribute('data-entry', '');
	}, box);
	return [...(await status(page)), ...(await accessibility(page)), ...(await targets(page)), ...(await overflow(page))];
}

/** Every check on one entry in one language. Sound and reduced motion are set before the page loads. */
export async function runChecks(page: Page, entry: Entry, lang: Lang): Promise<Record<Check, string[]>> {
	await page.addInitScript(() => {
		window.__tag = (el) => el.outerHTML.slice(0, el.outerHTML.indexOf('>') + 1).slice(0, 120);
		const heard: string[] = (window.__heard = []);
		// eslint-disable-next-line @typescript-eslint/unbound-method -- called below with the element as this
		const play = HTMLMediaElement.prototype.play;
		HTMLMediaElement.prototype.play = function () {
			if (!this.muted) heard.push(`a ${this.tagName.toLowerCase()} played sound`);
			return play.call(this);
		};
		const Context = window.AudioContext;
		window.AudioContext = class extends Context {
			constructor(options?: AudioContextOptions) {
				super(options);
				heard.push('an AudioContext was made');
			}
		};
	});
	await page.emulateMedia({ reducedMotion: 'reduce' });
	await open(page, entry, lang);
	const found = {
		sound: await sound(page),
		motion: await motion(page),
		status: await status(page),
		skip: await skip(page, lang),
		accessibility: await accessibility(page),
		targets: await targets(page),
		overflow: await overflow(page)
	};
	await pictures(page, entry, lang);
	return { ...found, 'no-character': await noCharacter(page, entry, lang) };
}
