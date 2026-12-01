// The gallery's sample state of SCR-40 (never imported by the app).
import type { NeedsInternetState } from './NeedsInternetSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [{ mockup: 'scr-40', state: {} satisfies NeedsInternetState, leads: { onOk: 'scr-09a' } }]
} as const;
