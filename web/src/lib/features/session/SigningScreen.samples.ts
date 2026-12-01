// The gallery's sample states of SCR-20 (never imported by the app). The sign, the counts and the seconds are
// samples. Once the window ends the app moves on to SCR-21 or SCR-22 by itself; the gallery opens those from its list.
import type { SigningState } from './SigningScreen.state.ts';

const base = {
	header: { title: 's10.l1', part: 2 },
	count: { n: 1, total: 3 },
	sign: 'letter.a',
	tries: { n: 1, total: 3 },
	hold: { left: 2, window: 3 }
} as const;
const leads = { onClose: 'scr-10a', onSkip: 'scr-23' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-20a', state: base satisfies SigningState, leads },
		{ mockup: 'scr-20b', state: { ...base, noHands: true } satisfies SigningState, leads }
	]
} as const;
