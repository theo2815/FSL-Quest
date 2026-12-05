// The gallery's sample states of SCR-58 (never imported by the app). The exam, its items and the date are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { ExamReviewState } from './ExamReviewScreen.state.ts';

const exam = { title: 'Alphabet Check 1', result: { n: 7, total: 10 } };
const leads = { onBack: 'scr-53a', onFlag: 'scr-60a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-58a',
			get state() {
				return {
					...exam,
					items: [
						{ n: 1, kind: 'watch-pick', result: 'right' },
						{ n: 2, kind: 'match', result: 'right' },
						{ n: 3, kind: 'watch-pick', result: 'miss', answer: { id: 'sign-b', word: t('letter.b') } },
						{ n: 4, kind: 'sign-check', sign: { id: 'sign-a', word: t('letter.a') }, result: 'not-passed' },
						{ n: 5, kind: 'sign-check', sign: { id: 'sign-c', word: t('letter.c') }, result: 'skipped' },
						{ n: 6, kind: 'match', result: 'right' },
						{ n: 7, kind: 'watch-pick', result: 'right' },
						{ n: 8, kind: 'sign-check', sign: { id: 'sign-b', word: t('letter.b') }, result: 'right' },
						{ n: 9, kind: 'watch-pick', result: 'right' },
						{ n: 10, kind: 'match', result: 'right' }
					]
				} satisfies ExamReviewState;
			},
			leads
		},
		{
			mockup: 'scr-58b',
			get state() {
				return { ...exam, opens: 'Dec 8, 5:00 PM', items: [] } satisfies ExamReviewState;
			},
			leads
		}
	]
} as const;
