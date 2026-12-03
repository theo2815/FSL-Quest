// The gallery's sample states of SCR-55 (never imported by the app). The class, the exam, its dates and its numbers
// are samples.
import type { ExamStartState } from './ExamStartScreen.state.ts';

const exam = { className: 'Grade 9 FSL Club', title: 'Alphabet Check 1', minutes: 20, items: 10 };
const once = { used: 0, allowed: 2 };

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-55a',
			state: { ...exam, status: 'open', date: 'Dec 8, 5:00 PM', attempts: once } satisfies ExamStartState,
			leads: { onBack: 'scr-53a', onStart: 'scr-56a', onReview: null, onCheck: null }
		},
		{
			mockup: 'scr-55b',
			state: { ...exam, status: 'not-open', date: 'Dec 8, 9:00 AM', attempts: once } satisfies ExamStartState,
			leads: { onBack: 'scr-53a', onStart: null, onReview: null, onCheck: null }
		},
		{
			mockup: 'scr-55c',
			state: { ...exam, status: 'not-downloaded', date: 'Dec 8, 9:00 AM', attempts: once, offline: true } satisfies ExamStartState,
			leads: { onBack: 'scr-53a', onStart: null, onReview: null, onCheck: null }
		},
		{
			mockup: 'scr-55d',
			state: { ...exam, status: 'cancelled', date: 'Dec 8, 9:00 AM', attempts: once } satisfies ExamStartState,
			leads: { onBack: 'scr-53a', onStart: null, onReview: null, onCheck: null }
		},
		{
			mockup: 'scr-55e',
			state: { ...exam, status: 'closed', date: 'Dec 8, 5:00 PM', attempts: { used: 2, allowed: 2 }, best: { n: 8, total: 10 } } satisfies ExamStartState,
			leads: { onBack: 'scr-53a', onStart: null, onReview: 'scr-58a', onCheck: null }
		}
	]
} as const;
