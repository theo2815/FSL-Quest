// The gallery's sample state of SCR-23 (never imported by the app). The lesson is a sample.
import type { SkippedState } from './SkippedScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-23',
			state: { header: { title: 's10.l1' }, lesson: 1 } satisfies SkippedState,
			leads: { onClose: 'scr-10a', onContinue: 'scr-24b' }
		}
	]
} as const;
