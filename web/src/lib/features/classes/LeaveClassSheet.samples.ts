// The gallery's sample state of SCR-63 (never imported by the app). The class name is a sample.
import type { LeaveClassState } from './LeaveClassSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-63a',
			state: { className: 'Grade 9 FSL Club' } satisfies LeaveClassState,
			leads: { onStay: 'scr-53a', onLeave: 'scr-09b' }
		}
	]
} as const;
