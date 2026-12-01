// The gallery's sample states of SCR-33 (never imported by the app).
import type { CertificateNeedsAccountState } from './CertificateNeedsAccountScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-33a',
			state: { title: 'fq.name' } satisfies CertificateNeedsAccountState,
			leads: { onClose: 'scr-09a', onSignUp: 'scr-03', onNotNow: 'scr-09a' }
		},
		{
			mockup: 'scr-33b',
			state: { title: 'fq.name', offline: true } satisfies CertificateNeedsAccountState,
			leads: { onClose: 'scr-09a', onSignUp: null, onNotNow: 'scr-09a' }
		}
	]
} as const;
