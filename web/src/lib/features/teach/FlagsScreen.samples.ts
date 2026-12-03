// The gallery's sample states of SCR-89 (never imported by the app). The names, the work and the signs are samples.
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
			state: {
				flags: [{ student: 'Ana Reyes', work: { kind: 'lesson', title: 'Colors' }, sign: 'sg.red', date: 'Dec 8' }],
				items: [
					{ student: 'Jun Perez', work: exam, n: 4, sign: 'tr.a', status: 'not-passed' },
					{ student: 'Jun Perez', work: exam, n: 5, sign: 'tr.c', status: 'skipped' },
					{ student: 'Bea Mendoza', work: { kind: 'assigned', course: 'everyday', lesson: 3 }, sign: 's12b.word', status: 'not-passed' }
				]
			} satisfies FlagsState,
			leads
		},
		{ mockup: 'scr-89b', state: { flags: [], items: [] } satisfies FlagsState, leads }
	]
} as const;
