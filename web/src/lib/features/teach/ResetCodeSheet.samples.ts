// The gallery's sample state of SCR-74's reset confirm (never imported by the app).
import type { ResetCodeState } from './ResetCodeSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [{ mockup: 'scr-74b', state: {} satisfies ResetCodeState, leads: { onKeep: 'scr-74a', onReset: 'scr-74a' } }]
} as const;
