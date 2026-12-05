// The gallery's sample state of SCR-26 (never imported by the app). The topic and the item count are samples.
import type { ChallengeStartState } from './ChallengeStartScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-26',
			state: { header: { title: 's10.challenge', run: 'challenge' }, items: 10 } satisfies ChallengeStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-27a' }
		},
		{
			// A Challenge with no camera step: quiz questions only (FR-48).
			mockup: 'scr-26-nocamera',
			state: {
				header: { title: 's10.challenge', run: 'challenge', noCamera: true },
				items: 10
			} satisfies ChallengeStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-27a' }
		}
	]
} as const;
