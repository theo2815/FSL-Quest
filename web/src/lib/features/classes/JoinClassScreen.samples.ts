// The gallery's sample states of SCR-50 (never imported by the app). The typed code is a sample.
import type { JoinClassState } from './JoinClassScreen.state.ts';

const leads = { onBack: 'scr-52', onNext: 'scr-51', onSignUp: null, onNotNow: null, onHome: 'scr-52' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-50a', state: { status: 'type', code: '' } satisfies JoinClassState, leads },
		{ mockup: 'scr-50b', state: { status: 'wrong', code: 'K7P2QX' } satisfies JoinClassState, leads },
		{ mockup: 'scr-50c', state: { status: 'wait', code: '' } satisfies JoinClassState, leads },
		{
			mockup: 'scr-50d',
			state: { status: 'guest', code: '' } satisfies JoinClassState,
			leads: { ...leads, onBack: 'scr-09a', onSignUp: 'scr-03', onNotNow: 'scr-09a' }
		},
		{ mockup: 'scr-50e', state: { status: 'offline', code: '' } satisfies JoinClassState, leads }
	]
} as const;
