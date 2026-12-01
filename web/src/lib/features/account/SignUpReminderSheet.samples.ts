// The gallery's sample states of SCR-07 (never imported by the app).
import type { SignUpReminderState } from './SignUpReminderSheet.state.ts';

const leads = { onSignUp: 'scr-03', onNotNow: 'scr-10b' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-07a', state: { moment: 'lesson' } satisfies SignUpReminderState, leads },
		{ mockup: 'scr-07b', state: { moment: 'topic' } satisfies SignUpReminderState, leads },
		{ mockup: 'scr-07c', state: { moment: 'final' } satisfies SignUpReminderState, leads }
	]
} as const;
