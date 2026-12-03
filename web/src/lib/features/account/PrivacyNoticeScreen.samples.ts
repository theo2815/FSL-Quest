// The gallery's sample states of SCR-03 (never imported by the app).
import type { PrivacyNoticeState } from './PrivacyNoticeScreen.state.ts';

// The Google sign-in is the system's own screen, so "I agree" and a retry that works lead to SCR-04.
export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-03',
			state: { status: 'ready' } satisfies PrivacyNoticeState,
			leads: { onBack: 'scr-02', onAgree: 'scr-04', onNotNow: 'scr-02', onTryAgain: null, onGuest: null }
		},
		{
			mockup: 'scr-03-offline',
			state: { status: 'offline' } satisfies PrivacyNoticeState,
			leads: { onBack: 'scr-02', onAgree: null, onNotNow: null, onTryAgain: 'scr-03', onGuest: 'scr-09a' }
		},
		{
			mockup: 'scr-03-error',
			state: { status: 'failed' } satisfies PrivacyNoticeState,
			leads: { onBack: 'scr-02', onAgree: null, onNotNow: 'scr-02', onTryAgain: 'scr-04', onGuest: null }
		},
		{
			// Opened from the Privacy notice row by a signed-in user (Settings or Account); Back returns to Settings.
			mockup: 'scr-03-read',
			state: { status: 'read' } satisfies PrivacyNoticeState,
			leads: { onBack: 'scr-38a', onAgree: null, onNotNow: null, onTryAgain: null, onGuest: null }
		}
	]
} as const;
