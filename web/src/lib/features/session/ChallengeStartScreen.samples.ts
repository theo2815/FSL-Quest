// The gallery's sample state of SCR-26 (never imported by the app). The topic and the item count are samples.
import type { ChallengeStartState } from './ChallengeStartScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-26',
			state: { header: { title: 's10.challenge', run: 'challenge' }, items: 10 } satisfies ChallengeStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-27a' }
		}
	]
} as const;
