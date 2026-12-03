// The gallery's sample states of SCR-83 (never imported by the app). The exam, the dates, the times and the numbers are
// samples.
import type { ExamRulesState } from './ExamRulesScreen.state.ts';

const leads = { onBack: 'scr-82a', onPublish: 'scr-73b', onSave: null, onCancelExam: null } as const;
const rules = {
	limit: '20',
	opens: { date: '2026-12-10', time: '09:00' },
	closes: { date: '2026-12-10', time: '17:00' },
	attempts: '2',
	shuffle: true,
	title: 'Alphabet Check 2',
	signs: ['tr.a', 'tr.b', 'tr.c', 'tr.d', 'tr.e', 'tr.j']
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-83a', state: { status: 'new', ...rules } satisfies ExamRulesState, leads },
		{
			mockup: 'scr-83b',
			state: { status: 'close-before-open', ...rules, closes: { date: '2026-12-09', time: '17:00' } } satisfies ExamRulesState,
			leads: { ...leads, onPublish: null }
		},
		{
			mockup: 'scr-83c',
			state: {
				status: 'open',
				...rules,
				opens: { date: '2026-12-08', time: '09:00' },
				closes: { date: '2026-12-08', time: '17:00' },
				title: 'Alphabet Check 1',
				closesAt: 'Dec 8, 5:00 PM',
				types: ['watch-pick', 'match', 'sign-check']
			} satisfies ExamRulesState,
			leads: { ...leads, onBack: null, onSave: 'scr-88a', onCancelExam: 'scr-84a' }
		},
		{ mockup: 'scr-83d', state: { status: 'offline', ...rules } satisfies ExamRulesState, leads: { ...leads, onPublish: null } },
		// The recap after a tap on Publish. The exam is open 15 minutes, less than its 20-minute limit, so it warns.
		{
			mockup: 'scr-83e',
			state: { status: 'new', ...rules, closes: { date: '2026-12-10', time: '09:15' }, recap: true } satisfies ExamRulesState,
			leads
		}
	]
} as const;
