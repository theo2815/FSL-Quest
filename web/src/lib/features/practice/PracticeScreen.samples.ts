// The gallery's sample states of SCR-36 (never imported by the app). The lessons and their stars are samples.
import type { PracticeState } from './PracticeScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-36',
			state: {
				offline: false,
				backup: 'backed-up',
				mistakes: 5,
				lessons: [
					{ name: 's36.r1', stars: 3 },
					{ name: 's36.r2', stars: 2 },
					{ name: 's36.r3', stars: 1 }
				],
				someLocked: true
			} satisfies PracticeState,
			leads: { onReview: 'scr-37', onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09b', onProgress: 'scr-35a', onSettings: 'scr-38a' }
		},
		{
			mockup: 'scr-36b',
			state: {
				offline: false,
				backup: 'on-phone',
				mistakes: 0,
				lessons: [{ name: 's36.r1', stars: 2 }],
				someLocked: false
			} satisfies PracticeState,
			leads: { onReview: null, onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09a', onProgress: 'scr-35b', onSettings: 'scr-38b' }
		}
	]
} as const;
