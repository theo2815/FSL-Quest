import type { Page } from '@playwright/test';
// Relative paths: Node refuses a package.json import target outside web/ (#shared works in Vite only).
import common from '../../shared/text/common.json' with { type: 'json' };
import session from '../../shared/text/session.json' with { type: 'json' };
import { expect, openLesson, setStandIn, test } from './app-fixture.ts';
import { blockOtherHosts } from './gallery-checks.ts';

// Camera browser project plumbing, stand-in switch and FSLQ_CAMERA_LIST override (S3-09c; F-213, F-253, F-260, F-270, F-432, F-439).
type Lang = 'en' | 'fil' | 'ceb';
const TEXT = { ...common, ...session } as Record<string, Record<Lang, string>>;
const say = (key: string, lang: Lang = 'en', slots: Record<string, string | number> = {}) =>
	TEXT[key][lang].replace(/\{(\w+)\}/g, (_, k: string) => String(slots[k]));

const DEFAULT_APP_URL = 'http://localhost:4173';

let otherHosts: string[] = [];

test.beforeEach(async ({ context, baseURL }, testInfo) => {
	const allow = testInfo.title.includes('default build') ? [new URL(DEFAULT_APP_URL).host] : [];
	otherHosts = await blockOtherHosts(context, baseURL!, allow);
});

test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

async function joinedScriptText(page: Page): Promise<string> {
	const urls = await page.evaluate(() => [
		...new Set(
			performance
				.getEntriesByType('resource')
				.map((e) => e.name)
				.filter((name) => new URL(name).pathname.endsWith('.js'))
		)
	]);
	expect(urls.length).toBeGreaterThan(0);
	const bodies = await Promise.all(urls.map(async (url) => (await page.request.get(url)).text()));
	return bodies.join('\n');
}

test('camera: the fake device gives a live video track', async ({ page }) => {
	await page.goto('/');
	const track = await page.evaluate(async () => {
		const stream = await navigator.mediaDevices.getUserMedia({ video: true });
		const [video] = stream.getTracks();
		const kind = video.kind;
		const beforeStop = video.readyState;
		video.stop();
		const afterStop = video.readyState;
		return { kind, beforeStop, afterStop };
	});
	expect(track).toEqual({ kind: 'video', beforeStop: 'live', afterStop: 'ended' });
});

test('camera: setStandIn puts the script in sessionStorage before the page loads', async ({ page }) => {
	await setStandIn(page, [{ kind: 'matched' }]);
	await page.goto('/');
	const stored = await page.evaluate(() => sessionStorage.getItem('fslq.standin'));
	expect(stored).toBe('{"script":[{"kind":"matched"}]}');
});

test('camera: the camera build holds the stand-in', async ({ page }) => {
	await openLesson(page, 'lesson-alphabet-1');
	const scripts = await joinedScriptText(page);
	expect(scripts).toContain('FSLQ-STANDIN');
});

test("camera: the camera build's fixture list gives Lesson 1 a Sign Check part", async ({ page }) => {
	await openLesson(page, 'lesson-alphabet-1');
	await expect(page.getByText(say('part.check'))).toBeVisible();
});

test('camera: FR-47 the default build holds no stand-in and its Lesson 1 has a Sign Check part from web/camera-list.json', async ({ page }) => {
	await page.goto(`${DEFAULT_APP_URL}/lesson/lesson-alphabet-1`);
	await page.getByRole('button').first().waitFor();
	const scripts = await joinedScriptText(page);
	expect(scripts).not.toContain('FSLQ-STANDIN');
	await expect(page.getByText(say('part.check'))).toBeVisible(); // S3-31aw: a dev build reads the website's list
});
