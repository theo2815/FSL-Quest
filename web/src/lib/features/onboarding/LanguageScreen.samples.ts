// The gallery's sample states of SCR-01 (never imported by the app).
import type { LanguageState } from './LanguageScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [{ mockup: 'scr-01', state: {} satisfies LanguageState, leads: { onPick: 'scr-02' } }]
} as const;
