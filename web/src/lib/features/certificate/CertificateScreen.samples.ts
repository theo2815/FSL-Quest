// The gallery's sample state of SCR-32 (never imported by the app). The name and the date are samples. The `state` is
// a getter, so the gallery's language switch reaches the title, the card and what it covered.
import { t } from '#lib/data/text.svelte.ts';
import type { CertificateState } from './CertificateScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-32',
			get state() {
				return {
					title: t('fq.name'),
					name: 'Ana Reyes',
					card: t('course.alphabet'),
					covered: t('cert.covered'),
					date: '29 November 2026'
				} satisfies CertificateState;
			},
			leads: { onClose: 'scr-09a', onContinue: 'scr-09a' }
		}
	]
} as const;
