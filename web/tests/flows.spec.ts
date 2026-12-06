import { expect, test, type Page } from '@playwright/test';
import { blockOtherHosts } from './gallery-checks.ts';

// The tap-through (UB-64): each flow of the vault's app/notes/flows-public.md and flows-class.md, tapped in the gallery
// by the words on its buttons, in English. A step is a tap (the button's words, then the state it must open) or a move
// with no tap (the camera, a loading screen, a sample the gallery cannot reach by a tap): those are not counted.
// Three flows have a tap count the notes promise: 5 to the first sign card, 3 to join a class, 4 to a first class code.
type Step = [tap: string | RegExp | null, to: string];
type Flow = { name: string; start: string; steps: Step[]; taps?: number };

const FLOWS: Flow[] = [
	{
		name: 'public 1, first open to the first sign card',
		start: 'scr-01',
		taps: 5,
		steps: [
			[/^English/, 'scr-02'],
			['Start learning', 'scr-09a'],
			[/^FSL Alphabet/, 'scr-10a'],
			[/Lesson 1 ·/, 'scr-11'],
			['Start', 'scr-12a']
		]
	},
	{
		name: 'public 2, a lesson: Learn, Quick Quiz, Sign Check, summary',
		start: 'scr-12a',
		steps: [
			['Next', 'scr-12b'],
			['Next', 'scr-13a'],
			[null, 'scr-13b'],
			['Next', 'scr-14'],
			[null, 'scr-14-settled'],
			['Next', 'scr-15b'],
			['Go to Sign Check', 'scr-16'],
			['Turn on the camera', 'scr-18a'],
			[null, 'scr-19'],
			['Start', 'scr-20a'],
			[null, 'scr-21'],
			['Next', 'scr-24a'],
			['Continue', 'scr-10b']
		]
	},
	{
		name: 'public 3, the camera fails, and "Skip for now"',
		start: 'scr-17a',
		steps: [
			['Try again', 'scr-16'],
			['Skip for now', 'scr-23'],
			['Continue', 'scr-24b']
		]
	},
	{
		name: 'public 4 and 5, a Challenge, a Final Quest, the certificate',
		start: 'scr-26',
		steps: [
			['Start', 'scr-27a'],
			[null, 'scr-27b'],
			['Skip for now', 'scr-28b'],
			['Continue', 'scr-29a'],
			['Start', 'scr-30a'],
			[/^Skip for now/, 'scr-30b'],
			['Next', 'scr-31a'],
			['See my certificate', 'scr-33a'] // a guest: the certificate needs an account (FR-63)
		]
	},
	{
		name: 'public 5, a guest is sent to sign up for the certificate',
		start: 'scr-33a',
		steps: [['Sign up with Google', 'scr-03']]
	},
	{
		name: 'public 6, guest to account',
		start: 'scr-02',
		steps: [
			['Log in or sign up', 'scr-03'],
			[/^I agree/, 'scr-04'],
			['Save and go on', 'scr-09b']
		]
	},
	{
		name: 'public 7 and 8, offline, the browser warning, installing',
		start: 'scr-40',
		steps: [
			['OK, got it', 'scr-09a'],
			[null, 'scr-08'],
			['OK, got it', 'scr-09a'],
			[null, 'scr-42a'],
			['Not now', 'scr-09a']
		]
	},
	{
		name: 'class 1, join a class',
		start: 'scr-52',
		taps: 3,
		steps: [
			['Join a class', 'scr-50a'],
			['Next', 'scr-51'],
			['Join', 'scr-53a']
		]
	},
	{
		name: 'class 2, class work',
		start: 'scr-52',
		steps: [
			[null, 'scr-53a'],
			[null, 'scr-54a'],
			['Start', 'scr-12a']
		]
	},
	{
		name: 'class 3, a timed exam',
		start: 'scr-55a',
		steps: [
			['Start', 'scr-56a'],
			[null, 'scr-56i'],
			['Next', 'scr-56b'],
			['Start', 'scr-56c'],
			['Next', 'scr-56g'],
			['Hand in now', 'scr-56h'],
			['Hand in now', 'scr-57a'],
			[null, 'scr-55e'],
			['See my answers', 'scr-58a']
		]
	},
	{
		name: 'class 4, "Camera was wrong" (now "Report a camera miss"), and a redo',
		start: 'scr-57a',
		steps: [
			['Report a camera miss', 'scr-60a'],
			['Send report', 'scr-60b'],
			[null, 'scr-61a'],
			['Redo item', 'scr-62']
		]
	},
	{
		name: "class 5, a teacher's first class",
		start: 'scr-09b',
		taps: 4,
		steps: [
			['Settings', 'scr-38a'],
			[/Teacher mode/i, 'scr-70'],
			['Create your first class', 'scr-72a'],
			['Create', 'scr-73a']
		]
	},
	{
		name: 'class 6, build a lesson, or assign a public one',
		start: 'scr-73b',
		steps: [
			['New lesson', 'scr-78a'],
			['Next', 'scr-79a'],
			['Publish', 'scr-73b'],
			['Assign a public lesson', 'scr-81a'],
			['Assign', 'scr-73b']
		]
	},
	{
		name: 'class 7, build an exam, then cancel it',
		start: 'scr-73b',
		steps: [
			['New exam', 'scr-82a'],
			['Next', 'scr-83a'],
			// The first Publish opens the recap sheet of what goes live (AF-42); the sheet's own Publish publishes.
			['Publish', 'scr-83a'],
			['Publish', 'scr-73b'],
			[null, 'scr-83c'],
			['Stop this exam for students', 'scr-84a'],
			['Cancel exam', 'scr-88a']
		]
	},
	{
		name: 'class 8, 9 and 10, results, the teacher pass, export',
		start: 'scr-73b',
		steps: [
			['Results', 'scr-87a'],
			['Exam results', 'scr-88a'],
			[null, 'scr-87a'],
			['Flags and camera items', 'scr-89a'],
			['Passed by teacher', 'scr-90a'],
			['Pass', 'scr-89b'],
			[null, 'scr-73b'],
			['Export grades', 'scr-92a'],
			['Download', 'scr-87a']
		]
	},
	{
		name: 'class, managing a class: the code, a student, the leaderboard, leaving',
		start: 'scr-73b',
		steps: [
			['Code tools', 'scr-74a'],
			['Reset code', 'scr-74b'],
			[null, 'scr-75a'],
			['Remove', 'scr-76a'],
			[null, 'scr-91a'],
			['Open leaderboard', 'scr-59a'],
			[null, 'scr-53a'],
			['Leave class', 'scr-63a'],
			['Leave class', 'scr-09b']
		]
	}
];

const at = (to: string) => new RegExp(`/gallery/screen/${to}(\\?|$)`);

async function tap(page: Page, words: string | RegExp) {
	// An open sheet sits on top of its screen: its controls come first.
	const sheet = page.locator('[data-entry] dialog[open]');
	const scope = (await sheet.count()) ? sheet.last() : page.locator('[data-entry]');
	const exact = typeof words === 'string';
	const control = scope
		.getByRole('button', { name: words, exact })
		.or(scope.getByRole('switch', { name: words, exact }));
	await control.first().click();
}

let otherHosts: string[] = [];
test.beforeEach(async ({ context, baseURL }) => {
	otherHosts = await blockOtherHosts(context, baseURL!);
});
test.afterEach(() => {
	expect(otherHosts, 'other hosts: requests that left the app').toEqual([]);
});

// The address changes before the next screen is drawn: wait for that screen's own entry. Attached, not visible: a
// sheet's entry box itself takes no room.
const drawn = (page: Page, state: string) => page.locator(`[data-entry="screen/${state}"]`).waitFor({ state: 'attached' });

for (const flow of FLOWS) {
	test(`flows: ${flow.name}`, async ({ page }) => {
		// A flow opens up to 13 screens in one test: on a busy laptop that is more than the usual 30 seconds.
		test.slow();
		await page.goto(`/gallery/screen/${flow.start}?lang=en`);
		await drawn(page, flow.start);
		let taps = 0;
		for (const [words, to] of flow.steps) {
			if (words === null) await page.goto(`/gallery/screen/${to}?lang=en`);
			else {
				await tap(page, words);
				taps++;
			}
			await expect(page, `${words ?? '(no tap)'} must open ${to}`).toHaveURL(at(to));
			await drawn(page, to);
		}
		if (flow.taps !== undefined) expect(taps, 'taps').toBe(flow.taps);
	});
}
