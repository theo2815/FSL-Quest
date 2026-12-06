// The gallery's sample state of SCR-40 (never imported by the app).
import type { NeedsInternetState } from './NeedsInternetSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-40', state: { what: 'login' } satisfies NeedsInternetState, leads: { onOk: 'scr-09a' } },
		// S2-29b: a lesson not yet on this device, tapped offline on the quest map; saving the app with no network.
		{ mockup: 'scr-40-lesson', state: { what: 'lesson' } satisfies NeedsInternetState, leads: { onOk: 'scr-10' } },
		{ mockup: 'scr-40-install', state: { what: 'install' } satisfies NeedsInternetState, leads: { onOk: 'scr-09a' } }
	]
} as const;
