// The gallery's sample states of SCR-29 (never imported by the app). The card and the counts are samples.
import type { FinalQuestStartState } from './FinalQuestStartScreen.state.ts';

const base = { card: 'course.alphabet', items: 20, pass: 16 } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-29a',
			state: {
				...base,
				header: { title: 'fq.name', run: 'final', backup: 'backed-up' }
			} satisfies FinalQuestStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-30a', onSignUp: null }
		},
		{
			mockup: 'scr-29b',
			state: {
				...base,
				header: { title: 'fq.name', run: 'final', backup: 'on-phone' },
				guest: true
			} satisfies FinalQuestStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-30a', onSignUp: 'scr-03' }
		},
		{
			// S2 has no account: the guest line says a pass is kept; no sign-up line or button (audit answer 3; s2-19-fix).
			mockup: 'scr-29-guest-no-signup',
			state: {
				...base,
				header: { title: 'fq.name', run: 'final', backup: 'on-phone' },
				guest: true
			} satisfies FinalQuestStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-30a' }
		},
		{
			// A Final Quest with no camera step: no skip or tries fact (FR-48).
			mockup: 'scr-29-nocamera',
			state: {
				...base,
				header: { title: 'fq.name', run: 'final', backup: 'backed-up', noCamera: true }
			} satisfies FinalQuestStartState,
			leads: { onClose: 'scr-10b', onStart: 'scr-30a', onSignUp: null }
		}
	]
} as const;
