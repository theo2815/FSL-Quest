// The gallery's sample states of SCR-54 (never imported by the app). The class, the lesson, the note and the dates
// are samples.
import type { ClassWorkStartState } from './ClassWorkStartScreen.state.ts';

const leads = { onClose: 'scr-53a', onStart: 'scr-12a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-54a',
			state: {
				kind: 'lesson',
				className: 'Grade 9 FSL Club',
				title: 'Greetings',
				due: 'Dec 5',
				note: 'Practise these 4 signs before our class on Friday.',
				signs: 4
			} satisfies ClassWorkStartState,
			leads
		},
		{
			mockup: 'scr-54b',
			state: { kind: 'assigned', className: 'Grade 9 FSL Club', course: 'everyday', lesson: 3, due: 'Dec 6' } satisfies ClassWorkStartState,
			leads
		}
	]
} as const;
