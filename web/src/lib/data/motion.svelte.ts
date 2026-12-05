// The map's "Pause motion" choice (owner decision 9, S3; WCAG 2.2.2): kept in the settings store, and still from the
// start on a device set to reduce motion.
import { store } from '#lib/data/store.ts';

/** Whether the map starts still: always on a device set to reduce motion, else as the user last left it. */
export function startsPaused(saved?: boolean): boolean {
	const reduce = typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
	return reduce || saved === true;
}

const setting = $state({ paused: startsPaused() });

/** Sets the choice from the stored one, read by loadSettings. */
export function loadPaused(saved?: boolean): void {
	setting.paused = startsPaused(saved);
}

export const paused = (): boolean => setting.paused;
export function setPaused(next: boolean): void {
	setting.paused = next;
	void store.settings.save({ paused: next }); // refused storage keeps it in memory; the choice still holds on this page
}
