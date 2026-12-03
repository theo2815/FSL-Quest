// The map's "Pause motion" choice (owner decision 9, S3; WCAG 2.2.2): remembered on this device, and still from the
// start on a device set to reduce motion. shortcut: one browser storage key, until the settings store of build stage
// S2 holds it.
const KEY = 'fslq.motion';

/** Whether the map starts still: always on a device set to reduce motion, else as the user last left it. */
export function startsPaused(): boolean {
	if (typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches) return true;
	try {
		return localStorage.getItem(KEY) === 'paused';
	} catch {
		return false; // no browser storage (the prerender, or storage refused): nothing was remembered
	}
}

const setting = $state({ paused: startsPaused() });

export const paused = (): boolean => setting.paused;
export function setPaused(next: boolean) {
	setting.paused = next;
	try {
		localStorage.setItem(KEY, next ? 'paused' : 'playing');
	} catch {
		// Not remembered; the choice still holds on this page.
	}
}
