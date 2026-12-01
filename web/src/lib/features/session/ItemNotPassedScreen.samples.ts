// The gallery's sample state of SCR-30's "On to the next item" (never imported by the app). The sign and the counts are
// samples. UB-45 adds the exam's state (SCR-56) here.
import type { ItemNotPassedState } from './ItemNotPassedScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-30b',
			state: {
				header: { title: 'fq.name', run: 'final', cameraOff: true },
				count: { n: 12, total: 20 },
				sign: 'letter.k'
			} satisfies ItemNotPassedState,
			leads: { onClose: 'scr-10b', onNext: 'scr-31a' }
		}
	]
} as const;
