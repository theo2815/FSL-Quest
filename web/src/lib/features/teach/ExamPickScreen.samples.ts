// The gallery's sample states of SCR-82 (never imported by the app). The exam name and which letters are on the camera
// list are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { ExamPickState } from './ExamPickScreen.state.ts';

const leads = { onBack: 'scr-73b', onPick: null, onType: null, onNext: 'scr-83a' } as const;
const alphabet = () =>
	({
		course: 'alphabet',
		signs: [
			{ id: 'sign-a', word: t('tr.a'), camera: true },
			{ id: 'sign-b', word: t('tr.b'), camera: true },
			{ id: 'sign-c', word: t('tr.c'), camera: true },
			{ id: 'sign-d', word: t('tr.d'), camera: true },
			{ id: 'sign-e', word: t('tr.e'), camera: true },
			{ id: 'sign-j', word: t('tr.j'), camera: false },
			{ id: 'sign-z', word: t('tr.z'), camera: false }
		]
	}) satisfies ExamPickState['courses'][number];

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-82a',
			get state() {
				return {
					name: 'Alphabet Check 2',
					courses: [alphabet()],
					picked: ['sign-a', 'sign-b', 'sign-c', 'sign-d', 'sign-e', 'sign-j'],
					types: ['watch-pick', 'match', 'sign-check']
				} satisfies ExamPickState;
			},
			leads
		},
		{
			mockup: 'scr-82b',
			get state() {
				return { name: '', courses: [alphabet()], picked: [], types: ['watch-pick', 'match', 'sign-check'] } satisfies ExamPickState;
			},
			leads: { ...leads, onNext: null }
		},
		{
			mockup: 'scr-82c',
			get state() {
				return { name: 'Moving letters', courses: [alphabet()], picked: ['sign-j', 'sign-z'], types: ['watch-pick'] } satisfies ExamPickState;
			},
			leads
		}
	]
} as const;
