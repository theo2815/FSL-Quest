// The gallery's sample state of SCR-19 (never imported by the app). The sign and the counts are samples until the
// lesson content exists.
import type { SignCheckReadyState } from './SignCheckReadyScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-19',
			state: {
				header: { title: 's10.l1', part: 2 },
				count: { n: 1, total: 3 },
				sign: 'letter.a',
				tries: { n: 1, total: 3 }
			} satisfies SignCheckReadyState,
			leads: { onClose: 'scr-10a', onStart: 'scr-20a', onSkip: 'scr-23' }
		}
	]
} as const;
