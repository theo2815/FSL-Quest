// The gallery's sample states of SCR-15 (never imported by the app). The counts, stars and points are samples.
import type { QuizResultState } from './QuizResultScreen.state.ts';

const header = { title: 's10.l1' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-15a',
			state: { header, right: 2, total: 5, need: 3 } satisfies QuizResultState,
			leads: { onClose: 'scr-10a', onRetry: 'scr-13a', onReview: 'scr-12a', onGo: null }
		},
		{
			mockup: 'scr-15b',
			state: { header, right: 4, total: 5, need: 3, passed: { stars: 2, points: 40 } } satisfies QuizResultState,
			leads: { onClose: 'scr-10a', onRetry: null, onReview: null, onGo: 'scr-16' }
		}
	]
} as const;
