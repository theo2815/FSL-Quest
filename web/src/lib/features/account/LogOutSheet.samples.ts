// The gallery's sample states of SCR-39's log out confirm (never imported by the app).
import type { LogOutState } from './LogOutSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-39b', state: { waiting: 0 } satisfies LogOutState, leads: { onLogOut: 'scr-02', onStay: 'scr-39a' } },
		{ mockup: 'scr-39c', state: { waiting: 2 } satisfies LogOutState, leads: { onLogOut: 'scr-02', onStay: 'scr-39e' } }
	]
} as const;
