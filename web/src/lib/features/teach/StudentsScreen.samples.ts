// The gallery's sample states of SCR-75 (never imported by the app). The class, the code, the names and the dates are
// samples.
import type { StudentsState } from './StudentsScreen.state.ts';

const page = { className: 'Grade 9 FSL Club', code: 'HX7RP3', work: 5 };
const leads = {
	onBack: 'scr-71a',
	onCopy: null,
	onRemove: 'scr-76a',
	onWork: 'scr-73b',
	onResults: 'scr-87a',
	onClassSettings: 'scr-91a',
	onPractice: 'scr-36',
	onProgress: 'scr-35a',
	onSettings: 'scr-70'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-75a',
			state: {
				...page,
				students: [
					{ name: 'Ana Reyes', joined: 'Nov 20', done: 5 },
					{ name: 'Bea Mendoza', joined: 'Nov 20', done: 3 },
					{ name: 'Jun Perez', joined: 'Nov 21', done: 4 },
					{ name: 'Leo Diaz', joined: 'Nov 24', done: 0 },
					{ name: 'Maria Santos', joined: 'Nov 27', done: 2 }
				]
			} satisfies StudentsState,
			leads
		},
		{ mockup: 'scr-75b', state: { ...page, students: [] } satisfies StudentsState, leads: { ...leads, onWork: 'scr-73a' } }
	]
} as const;
