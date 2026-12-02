// The gallery's sample state of SCR-39's delete confirm (never imported by the app).
import type { DeleteAccountState } from './DeleteAccountSheet.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [{ mockup: 'scr-39d', state: {} satisfies DeleteAccountState, leads: { onKeep: 'scr-39a', onDelete: 'scr-01' } }]
} as const;
