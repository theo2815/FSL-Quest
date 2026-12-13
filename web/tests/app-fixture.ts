// What a test of the real app starts from (S2-10b, F-016): stored rows put on the device, a fixed clock, a lesson
// opened at its address. The database and store names are the ones of vault _project/architecture/data-model.md.
import type { Page } from '@playwright/test';
import type { CheckerFailure } from '../src/lib/signcheck/signchecker.ts';
import { STANDIN_KEY, type StandInStep } from '../src/lib/signcheck/standin.ts';

export { expect, test } from '@playwright/test';

/** Rows per store, one or a list; the settings row gets its key, a `best` row needs its `id`, a `run` row its `planId`, a
 *  `badges` row its `id` and `earnedAt`, a `notes` row `{ sign, missed, missedAt, firstTryPass }` (src/lib/data/store.ts). */
export type Rows = { settings?: object; best?: object | object[]; run?: object; badges?: object | object[]; notes?: object | object[] };

/** Writes the rows straight into the app's IndexedDB, after the app made it, then reloads so the app reads them. The
 *  settings row says the browser warning was shown (S2-29b), so it does not cover Home; a test of the warning seeds
 *  `settings: { browserWarned: false }`. */
export async function seed(page: Page, rows: Rows): Promise<void> {
	rows = { ...rows, settings: { browserWarned: true, ...rows.settings } };
	await page.goto('/');
	// The start page moves on only once the app has opened its database and read the settings (S2-21: to the language
	// choice on a first open, else to Home).
	await page.waitForURL(/\/(language|home)$/);
	await page.evaluate(
		(rows) =>
			new Promise<void>((done, fail) => {
				const open = indexedDB.open('fsl-quest');
				open.onerror = () => fail(new Error(`seed: ${open.error}`));
				open.onsuccess = () => {
					const db = open.result;
					const stores = Object.keys(rows);
					const tx = db.transaction(stores, 'readwrite');
					for (const name of stores)
						for (const row of [rows[name as keyof typeof rows] as object | object[]].flat()) {
							const store = tx.objectStore(name);
							if (name !== 'settings') store.put(row);
							// The one settings row: the fields given are laid over the stored ones.
							else store.get('app').onsuccess = (e) => store.put({ ...((e.target as IDBRequest).result as object | undefined), key: 'app', ...row });
						}
					tx.oncomplete = () => (db.close(), done());
					tx.onerror = () => fail(new Error(`seed: ${tx.error}`));
				};
			}),
		rows
	);
	await page.reload();
}

/** The page's clock starts at `iso` (core is handed its time; this is the time the app hands in). */
export const at = (page: Page, iso: string): Promise<void> => page.clock.install({ time: iso });

/** Opens a lesson at its address and waits until it has drawn a screen (every lesson screen and the missing page
 *  hold a button; the loading line does not). */
export async function openLesson(page: Page, id: string): Promise<void> {
	await page.goto(`/lesson/${id}`);
	await page.getByRole('button').first().waitFor();
}

/** Puts a scripted stand-in answer list into sessionStorage before the page loads (S3-09c). */
export async function setStandIn(
	page: Page,
	script: StandInStep[],
	opts: { failStart?: CheckerFailure; loadMs?: number } = {}
): Promise<void> {
	await page.addInitScript(
		([key, value]) => sessionStorage.setItem(key, value),
		[STANDIN_KEY, JSON.stringify({ script, ...opts })] as const
	);
}
