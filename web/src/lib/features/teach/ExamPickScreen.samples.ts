// The gallery's sample states of SCR-82 (never imported by the app). The exam name and which letters are on the camera
// list are samples.
import type { ExamPickState } from './ExamPickScreen.state.ts';

const leads = { onBack: 'scr-73b', onPick: null, onType: null, onNext: 'scr-83a' } as const;
const alphabet = {
	course: 'alphabet',
	signs: [
		{ word: 'tr.a', camera: true },
		{ word: 'tr.b', camera: true },
		{ word: 'tr.c', camera: true },
		{ word: 'tr.d', camera: true },
		{ word: 'tr.e', camera: true },
		{ word: 'tr.j', camera: false },
		{ word: 'tr.z', camera: false }
	]
} satisfies ExamPickState['courses'][number];

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-82a',
			state: {
				name: 'Alphabet Check 2',
				courses: [alphabet],
				picked: ['tr.a', 'tr.b', 'tr.c', 'tr.d', 'tr.e', 'tr.j'],
				types: ['watch-pick', 'match', 'sign-check']
			} satisfies ExamPickState,
			leads
		},
		{
			mockup: 'scr-82b',
			state: { name: '', courses: [alphabet], picked: [], types: ['watch-pick', 'match', 'sign-check'] } satisfies ExamPickState,
			leads: { ...leads, onNext: null }
		},
		{
			mockup: 'scr-82c',
			state: { name: 'Moving letters', courses: [alphabet], picked: ['tr.j', 'tr.z'], types: ['watch-pick'] } satisfies ExamPickState,
			leads
		}
	]
} as const;
