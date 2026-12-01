// The gallery's sample states of SCR-04 (never imported by the app).
import type { CheckNameState } from './CheckNameScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-04',
			state: { first: 'Ana', last: 'Reyes', backedUp: true, left: false } satisfies CheckNameState,
			leads: { onSave: 'scr-09b' }
		},
		{
			mockup: 'scr-04-error',
			state: { first: '', last: 'Reyes', backedUp: false, left: true } satisfies CheckNameState,
			leads: { onSave: 'scr-09b' }
		}
	]
} as const;
