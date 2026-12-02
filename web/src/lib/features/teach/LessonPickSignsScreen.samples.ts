// The gallery's sample states of SCR-78 (never imported by the app). The search word is a sample.
import type { LessonPickSignsState } from './LessonPickSignsScreen.state.ts';

const leads = { onBack: 'scr-73b', onSearch: null, onPick: null, onNext: 'scr-79a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-78a',
			state: {
				status: 'pick',
				search: '',
				courses: [
					{ course: 'everyday', signs: [{ word: 'sg.hello' }, { word: 'sg.morning' }, { word: 'sg.afternoon' }, { word: 's12b.word' }, { word: 'sg.bye' }, { word: 'sg.sorry' }] },
					{ course: 'school', signs: [{ word: 'sg.teacher', locked: true }, { word: 'sg.book', locked: true }] }
				],
				picked: ['sg.hello', 'sg.morning', 's12b.word', 'sg.bye']
			} satisfies LessonPickSignsState,
			leads
		},
		{
			mockup: 'scr-78b',
			state: {
				status: 'few',
				search: '',
				courses: [{ course: 'everyday', signs: [{ word: 'sg.hello' }, { word: 'sg.morning' }, { word: 'sg.afternoon' }, { word: 's12b.word' }] }],
				picked: ['sg.hello', 'sg.morning']
			} satisfies LessonPickSignsState,
			leads: { ...leads, onNext: null }
		},
		{
			mockup: 'scr-78c',
			state: {
				status: 'full',
				search: '',
				courses: [
					{
						course: 'everyday',
						signs: [{ word: 'sg.hello' }, { word: 'sg.morning' }, { word: 'sg.afternoon' }, { word: 's12b.word' }, { word: 'sg.bye' }, { word: 'sg.sorry' }, { word: 'sg.please' }]
					},
					{ course: 'school', signs: [{ word: 'sg.teacher', locked: true }, { word: 'sg.book', locked: true }] }
				],
				picked: ['sg.hello', 'sg.morning', 'sg.afternoon', 's12b.word', 'sg.bye', 'sg.sorry', 'sg.please', 'sg.teacher']
			} satisfies LessonPickSignsState,
			leads
		},
		{
			mockup: 'scr-78d',
			state: { status: 'none', search: 'kalabaw', courses: [], picked: ['sg.hello', 'sg.morning', 's12b.word', 'sg.bye'] } satisfies LessonPickSignsState,
			leads
		}
	]
} as const;
