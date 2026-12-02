// The gallery's sample states of SCR-90 (never imported by the app). The students, the work and the signs are samples.
// The flags list is U9b: the pass and the cancel lead nowhere yet.
import type { TeacherPassState } from './TeacherPassSheet.state.ts';

const leads = { onPass: null, onCancel: null } as const;
const ana = { student: 'Ana Reyes', work: { kind: 'lesson', title: 'Colors' }, sign: 'sg.red' } as const;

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
				checked: true,
				offline: false
			} satisfies TeacherPassState,
			leads
		},
		{ mockup: 'scr-90c', state: { ...ana, checked: false, offline: true } satisfies TeacherPassState, leads }
	]
} as const;
