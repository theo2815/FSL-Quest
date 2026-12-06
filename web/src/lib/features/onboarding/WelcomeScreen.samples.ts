// The gallery's sample states of SCR-02 (never imported by the app).
import type { WelcomeState } from './WelcomeScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-02', state: { offline: false } satisfies WelcomeState, leads: { onStart: 'scr-09a', onLogin: 'scr-03' } },
		{ mockup: 'scr-02-offline', state: { offline: true } satisfies WelcomeState, leads: { onStart: 'scr-09a', onLogin: null } },
		// S2 has no account: no log in button (audit answer 3).
		{ mockup: 'scr-02-guest-only', state: { offline: false } satisfies WelcomeState, leads: { onStart: 'scr-09a' } }
	]
} as const;
