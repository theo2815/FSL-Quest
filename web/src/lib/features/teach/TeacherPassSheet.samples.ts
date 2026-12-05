// The gallery's sample states of SCR-90 (never imported by the app). The students, the work and the signs are samples.
// A pass leads to the flags list with nothing left to check.
import { t } from '#lib/data/text.svelte.ts';
import type { TeacherPassState } from './TeacherPassSheet.state.ts';

const leads = { onPass: 'scr-89b', onCancel: 'scr-89a' } as const;
const ana = () => ({ student: 'Ana Reyes', work: { kind: 'lesson', title: 'Colors' }, sign: { id: 'sign-red', word: t('sg.red') }, status: 'flagged' }) as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-90a',
			get state() {
				return { ...ana(), checked: true, offline: false } satisfies TeacherPassState;
			},
			leads
		},
		{
			mockup: 'scr-90b',
			get state() {
				return {
					student: 'Bea Mendoza',
					work: { kind: 'assigned', course: 'everyday', lesson: 3 },
					sign: { id: 'sign-thank-you', word: t('s12b.word') },
					status: 'skipped',
					checked: true,
					offline: false
				} satisfies TeacherPassState;
			},
			leads
		},
		{
			mockup: 'scr-90c',
			get state() {
				return { ...ana(), checked: false, offline: true } satisfies TeacherPassState;
			},
			leads
		},
		// As the app opens it (OS-20): the box unticked and Pass off until the teacher ticks it.
		{
			mockup: 'scr-90d',
			get state() {
				return { ...ana(), status: 'not-passed', checked: false, offline: false } satisfies TeacherPassState;
			},
			leads
		}
	]
} as const;
