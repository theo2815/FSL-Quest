// The gallery's sample state of SCR-51 (never imported by the app). The class and the teacher are samples.
import type { JoinConfirmState } from './JoinConfirmScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-51',
			state: { className: 'Grade 9 FSL Club', teacher: 'Ms. Lea Cruz' } satisfies JoinConfirmState,
			leads: { onBack: 'scr-50a', onJoin: 'scr-53a', onCancel: 'scr-52' }
		}
	]
} as const;
