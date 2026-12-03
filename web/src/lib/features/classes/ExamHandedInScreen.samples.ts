// The gallery's sample states of SCR-57 (never imported by the app). The exam, its result and the date are samples.
import type { ExamHandedInState } from './ExamHandedInScreen.state.ts';

const exam = { title: 'Alphabet Check 1', result: { n: 7, total: 10 }, reviewOpens: 'Dec 8, 5:00 PM' };
const leads = { onBack: 'scr-53a', onFlag: 'scr-60a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-57a',
			state: { ...exam, skipped: 1, attempt: { n: 1, total: 2 }, sent: true, flaggable: true } satisfies ExamHandedInState,
			leads
		},
		{
			mockup: 'scr-57b',
			state: { ...exam, skipped: 0, timeUp: true, sent: false, offline: true } satisfies ExamHandedInState,
			leads
		},
		{
			// Time is up while online: sent at once (FR-98).
			mockup: 'scr-57c',
			state: { ...exam, skipped: 0, attempt: { n: 2, total: 2 }, timeUp: true, sent: true } satisfies ExamHandedInState,
			leads
		}
	]
} as const;
