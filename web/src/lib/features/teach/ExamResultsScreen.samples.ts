// The gallery's sample states of SCR-88 (never imported by the app). The exam, the names, the results and the times are
// samples. One attempt and the extra attempts are the sheet's states (AttemptSheet, scr-88b and scr-88c).
import type { ExamResultsState } from './ExamResultsScreen.state.ts';

const none = { extra: 0, skipped: 0, late: false };
const leads = {
	onBack: 'scr-87a',
	onOpen: 'scr-88b',
	onEditExam: 'scr-83c',
	onFlags: 'scr-89a',
	onWork: 'scr-73b',
	onStudents: 'scr-75a',
	onClassSettings: 'scr-91a',
	onPractice: 'scr-36',
	onProgress: 'scr-35a',
	onSettings: 'scr-70'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-88a',
			state: {
				title: 'Alphabet Check 1',
				status: 'closed',
				date: 'Dec 8, 5:00 PM',
				allowed: 2,
				students: [
					{ ...none, name: 'Ana Reyes', attempts: 1, best: { right: 8, total: 10 }, skipped: 1 },
					{ ...none, name: 'Bea Mendoza', attempts: 2, best: { right: 9, total: 10 } },
					{ ...none, name: 'Jun Perez', attempts: 1, best: { right: 7, total: 10 }, late: true },
					{ ...none, name: 'Leo Diaz', attempts: 0 },
					{ ...none, name: 'Maria Santos', attempts: 2, extra: 1, best: { right: 10, total: 10 } }
				]
			} satisfies ExamResultsState,
			leads
		},
		{
			mockup: 'scr-88d',
			state: { title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM', allowed: 2, students: [] } satisfies ExamResultsState,
			leads
		}
	]
} as const;
