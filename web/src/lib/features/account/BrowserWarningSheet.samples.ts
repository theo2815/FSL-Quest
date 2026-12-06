// The gallery's sample states of SCR-08 (never imported by the app).
import type { BrowserWarningState } from './BrowserWarningSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-08', state: {} satisfies BrowserWarningState, leads: { onSignUp: 'scr-03', onOk: 'scr-09a' } },
		// S2 has no account: the words stay, the sign-up button does not (audit answer 3).
		{ mockup: 'scr-08-no-signup', state: {} satisfies BrowserWarningState, leads: { onOk: 'scr-09a' } }
	]
} as const;
