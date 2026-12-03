// The gallery's sample states of SCR-90 (never imported by the app). The students, the work and the signs are samples.
// A pass leads to the flags list with nothing left to check.
import type { TeacherPassState } from './TeacherPassSheet.state.ts';

const leads = { onPass: 'scr-89b', onCancel: 'scr-89a' } as const;
const ana = { student: 'Ana Reyes', work: { kind: 'lesson', title: 'Colors' }, sign: 'sg.red', status: 'flagged' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-90a', state: { ...ana, checked: true, offline: false } satisfies TeacherPassState, leads },
		{
			mockup: 'scr-90b',
			state: {
				student: 'Bea Mendoza',
				work: { kind: 'assigned', course: 'everyday', lesson: 3 },
				sign: 's12b.word',
				status: 'skipped',
				checked: true,
				offline: false
			} satisfies TeacherPassState,
			leads
		},
		{ mockup: 'scr-90c', state: { ...ana, checked: false, offline: true } satisfies TeacherPassState, leads },
		// As the app opens it (OS-20): the box unticked and Pass off until the teacher ticks it.
		{ mockup: 'scr-90d', state: { ...ana, status: 'not-passed', checked: false, offline: false } satisfies TeacherPassState, leads }
	]
} as const;
