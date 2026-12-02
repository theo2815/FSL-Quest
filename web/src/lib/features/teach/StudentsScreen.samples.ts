// The gallery's sample states of SCR-75 (never imported by the app). The class, the code, the names and the dates are
// samples. Results and the class settings are U9: they lead nowhere yet.
import type { StudentsState } from './StudentsScreen.state.ts';

const page = { className: 'Grade 9 FSL Club', code: 'HX7RP3' };
const leads = {
	onBack: 'scr-71a',
	onCopy: null,
	onRemove: 'scr-76a',
	onWork: 'scr-73b',
	onResults: null,
	onClassSettings: null,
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
					{ name: 'Ana Reyes', joined: 'Nov 20' },
					{ name: 'Bea Mendoza', joined: 'Nov 20' },
					{ name: 'Jun Perez', joined: 'Nov 21' },
					{ name: 'Leo Diaz', joined: 'Nov 24' },
					{ name: 'Maria Santos', joined: 'Nov 27' }
				]
			} satisfies StudentsState,
			leads
		},
		{ mockup: 'scr-75b', state: { ...page, students: [] } satisfies StudentsState, leads: { ...leads, onWork: 'scr-73a' } }
	]
} as const;
