// The gallery's sample states of SCR-57 (never imported by the app). The exam, its result and the date are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { ExamHandedInState } from './ExamHandedInScreen.state.ts';

const exam = { title: 'Alphabet Check 1', result: { n: 7, total: 10 }, reviewOpens: 'Dec 8, 5:00 PM' };
const leads = { onBack: 'scr-53a', onFlag: 'scr-60a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			// Three camera items to flag: two not passed after 3 tries (FR-101), one skipped (FR-99).
			mockup: 'scr-57a',
			get state() {
				return {
					...exam,
					skipped: 1,
					attempt: { n: 1, total: 2 },
					sent: true,
					flag: [
						{ n: 4, kind: 'sign-check', sign: { id: 'sign-a', word: t('letter.a') }, result: 'not-passed' },
						{ n: 5, kind: 'sign-check', sign: { id: 'sign-c', word: t('letter.c') }, result: 'skipped' },
						{ n: 8, kind: 'sign-check', sign: { id: 'sign-b', word: t('letter.b') }, result: 'not-passed' }
					]
				} satisfies ExamHandedInState;
			},
			leads
		},
		{
			mockup: 'scr-57b',
			get state() {
				return { ...exam, skipped: 0, timeUp: true, sent: false, offline: true } satisfies ExamHandedInState;
			},
			leads
		},
		{
			// Time is up while online: sent at once (FR-98), with one camera item to flag.
			mockup: 'scr-57c',
			get state() {
				return {
					...exam,
					skipped: 0,
					attempt: { n: 2, total: 2 },
					timeUp: true,
					sent: true,
					flag: [{ n: 4, kind: 'sign-check', sign: { id: 'sign-a', word: t('letter.a') }, result: 'not-passed' }]
				} satisfies ExamHandedInState;
			},
			leads
		}
	]
} as const;
