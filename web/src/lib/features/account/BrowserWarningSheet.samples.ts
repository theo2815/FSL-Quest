// The gallery's sample states of SCR-08 (never imported by the app).
import type { BrowserWarningState } from './BrowserWarningSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-08', state: {} satisfies BrowserWarningState, leads: { onSignUp: 'scr-03', onOk: 'scr-09a' } },
		// S2 has no account: no sign-up button, and no line asks to sign up (audit answer 3; s2-19-fix).
		{ mockup: 'scr-08-no-signup', state: {} satisfies BrowserWarningState, leads: { onOk: 'scr-09a' } }
	]
} as const;
