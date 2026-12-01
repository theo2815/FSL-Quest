// The gallery's sample state of SCR-21 (never imported by the app). The sign and the count are samples.
import type { SignPassedState } from './SignPassedScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-21',
			state: { header: { title: 's10.l1', part: 2 }, count: { n: 1, total: 3 }, sign: 'letter.a' } satisfies SignPassedState,
			leads: { onClose: 'scr-10a', onNext: 'scr-24a', onSkip: 'scr-23' }
		}
	]
} as const;
