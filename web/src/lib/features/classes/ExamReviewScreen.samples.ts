// The gallery's sample states of SCR-58 (never imported by the app). The exam, its items and the date are samples.
// "Camera was wrong?" opens SCR-60, which comes with UB-46, so it leads nowhere yet.
import type { ExamReviewState } from './ExamReviewScreen.state.ts';

const exam = { title: 'Alphabet Check 1', result: { n: 7, total: 10 } };
const leads = { onBack: 'scr-53a', onFlag: null } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-58a',
			state: {
				...exam,
				items: [
					{ n: 1, kind: 'watch-pick', result: 'right' },
					{ n: 2, kind: 'match', result: 'right' },
					{ n: 3, kind: 'watch-pick', result: 'miss', answer: 'letter.b' },
					{ n: 4, kind: 'sign-check', sign: 'letter.a', result: 'not-passed' },
					{ n: 5, kind: 'sign-check', sign: 'letter.c', result: 'skipped' },
					{ n: 6, to: 10, result: 'right' }
				]
			} satisfies ExamReviewState,
			leads
		},
		{ mockup: 'scr-58b', state: { ...exam, opens: 'Dec 8, 5:00 PM', items: [] } satisfies ExamReviewState, leads }
	]
} as const;
