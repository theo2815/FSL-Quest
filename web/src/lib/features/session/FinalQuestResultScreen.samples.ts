// The gallery's sample states of SCR-31 (never imported by the app). The counts, points and badge are samples.
// "Review my mistakes" leads to Practice (SCR-36), which UB-40 builds.
import type { FinalQuestResultState } from './FinalQuestResultScreen.state.ts';

const header = { title: 'fq.name', run: 'final' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-31a',
			state: {
				header,
				passed: true,
				items: { n: 18, total: 20 },
				need: 16,
				points: 200,
				badge: 'badge.alpha'
			} satisfies FinalQuestResultState,
			leads: { onClose: 'scr-10b', onCertificate: 'scr-32', onTryAgain: null, onReview: null, onMap: null }
		},
		{
			mockup: 'scr-31b',
			state: { header, passed: false, items: { n: 14, total: 20 }, need: 16, skipped: 2 } satisfies FinalQuestResultState,
			leads: { onClose: 'scr-10b', onCertificate: null, onTryAgain: 'scr-29a', onReview: null, onMap: 'scr-10b' }
		}
	]
} as const;
