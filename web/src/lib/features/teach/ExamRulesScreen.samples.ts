// The gallery's sample states of SCR-83 (never imported by the app). The exam, the dates, the times and the numbers are
// samples.
import { t } from '#lib/data/text.svelte.ts';
import type { ExamRulesState } from './ExamRulesScreen.state.ts';

const leads = { onBack: 'scr-82a', onPublish: 'scr-73b', onSave: null, onCancelExam: null } as const;
const rules = () => ({
	limit: '20',
	opens: { date: '2026-12-10', time: '09:00' },
	closes: { date: '2026-12-10', time: '17:00' },
	attempts: '2',
	shuffle: true,
	title: 'Alphabet Check 2',
	signs: [
		{ id: 'sign-a', word: t('tr.a') },
		{ id: 'sign-b', word: t('tr.b') },
		{ id: 'sign-c', word: t('tr.c') },
		{ id: 'sign-d', word: t('tr.d') },
		{ id: 'sign-e', word: t('tr.e') },
		{ id: 'sign-j', word: t('tr.j') }
	]
}) as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-83a',
			get state() {
				return { status: 'new', ...rules() } satisfies ExamRulesState;
			},
			leads
		},
		{
			mockup: 'scr-83b',
			get state() {
				return { status: 'close-before-open', ...rules(), closes: { date: '2026-12-09', time: '17:00' } } satisfies ExamRulesState;
			},
			leads: { ...leads, onPublish: null }
		},
		{
			mockup: 'scr-83c',
			get state() {
				return {
					status: 'open',
					...rules(),
					opens: { date: '2026-12-08', time: '09:00' },
					closes: { date: '2026-12-08', time: '17:00' },
					title: 'Alphabet Check 1',
					closesAt: 'Dec 8, 5:00 PM',
					types: ['watch-pick', 'match', 'sign-check']
				} satisfies ExamRulesState;
			},
			leads: { ...leads, onBack: null, onSave: 'scr-88a', onCancelExam: 'scr-84a' }
		},
		{
			mockup: 'scr-83d',
			get state() {
				return { status: 'offline', ...rules() } satisfies ExamRulesState;
			},
			leads: { ...leads, onPublish: null }
		},
		// The recap after a tap on Publish. The exam is open 15 minutes, less than its 20-minute limit, so it warns.
		{
			mockup: 'scr-83e',
			get state() {
				return { status: 'new', ...rules(), closes: { date: '2026-12-10', time: '09:15' }, recap: true } satisfies ExamRulesState;
			},
			leads
		}
	]
} as const;
