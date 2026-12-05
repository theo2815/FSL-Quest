// The gallery's sample states of SCR-89 (never imported by the app). The names, the work and the signs are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { FlagsState } from './FlagsScreen.state.ts';

const exam = { kind: 'exam', title: 'Alphabet Check 1' } as const;
const leads = {
	onBack: 'scr-87a',
	onPass: 'scr-90a',
	onExcuse: 'scr-88e',
	onRedo: 'scr-88f',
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
			mockup: 'scr-89a',
			get state() {
				return {
					flags: [{ student: 'Ana Reyes', work: { kind: 'lesson', title: 'Colors' }, sign: { id: 'sign-red', word: t('sg.red') }, date: 'Dec 8' }],
					items: [
						{ student: 'Jun Perez', work: exam, n: 4, sign: { id: 'sign-a', word: t('tr.a') }, status: 'not-passed' },
						{ student: 'Jun Perez', work: exam, n: 5, sign: { id: 'sign-c', word: t('tr.c') }, status: 'skipped' },
						{ student: 'Bea Mendoza', work: { kind: 'assigned', course: 'everyday', lesson: 3 }, sign: { id: 'sign-thank-you', word: t('s12b.word') }, status: 'not-passed' }
					]
				} satisfies FlagsState;
			},
			leads
		},
		{
			mockup: 'scr-89b',
			get state() {
				return { flags: [], items: [] } satisfies FlagsState;
			},
			leads
		}
	]
} as const;
