// The gallery's sample state of SCR-56h (never imported by the app). The counts are samples.
import type { HandInState } from './HandInSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-56h',
			state: { unanswered: 3, total: 10 } satisfies HandInState,
			leads: { onStay: 'scr-56a', onHandIn: 'scr-57a' }
		}
	]
} as const;
