// The gallery's sample states of SCR-18 (never imported by the app). Ready, the app moves on to SCR-19 by itself;
// the gallery has no event for that, so scr-19 is opened from the list.
import type { CheckerLoadingState } from './CheckerLoadingScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-18a',
			state: { header: { title: 's10.l1', part: 2 } } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: null, onSkip: 'scr-23' }
		},
		{
			mockup: 'scr-18b',
			state: { header: { title: 's10.l1', cameraOff: true }, failed: true } satisfies CheckerLoadingState,
			leads: { onClose: 'scr-10a', onTryAgain: 'scr-18a', onSkip: 'scr-23' }
		}
	]
} as const;
