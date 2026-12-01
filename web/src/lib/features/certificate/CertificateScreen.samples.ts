// The gallery's sample state of SCR-32 (never imported by the app). The name and the date are samples.
import type { CertificateState } from './CertificateScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-32',
			state: {
				title: 'fq.name',
				name: 'Ana Reyes',
				card: 'course.alphabet',
				covered: 'cert.covered',
				date: '29 November 2026'
			} satisfies CertificateState,
			leads: { onClose: 'scr-09a', onContinue: 'scr-09a' }
		}
	]
} as const;
