// The gallery's sample states of SCR-81 (never imported by the app). The dates are samples.
import type { AssignLessonState } from './AssignLessonScreen.state.ts';

const leads = { onBack: 'scr-73b', onCourse: null, onAssign: 'scr-73b' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-81a',
			state: { status: 'pick', course: 'everyday', lessons: [{ n: 1 }, { n: 2 }, { n: 3 }, { n: 4 }], lesson: 3, due: '2026-12-06' } satisfies AssignLessonState,
			leads
		},
		{
			mockup: 'scr-81b',
			state: {
				status: 'assigned',
				course: 'everyday',
				lessons: [{ n: 1 }, { n: 2 }, { n: 3, assigned: 'Dec 6' }, { n: 4 }],
				due: ''
			} satisfies AssignLessonState,
			leads
		},
		{
			mockup: 'scr-81c',
			state: { status: 'offline', course: 'everyday', lessons: [{ n: 1 }, { n: 2 }, { n: 3 }, { n: 4 }], lesson: 3, due: '2026-12-06' } satisfies AssignLessonState,
			leads: { ...leads, onAssign: null }
		}
	]
} as const;
