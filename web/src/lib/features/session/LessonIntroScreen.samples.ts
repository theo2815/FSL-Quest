// The gallery's sample state of SCR-11 (never imported by the app). The lesson name is a sample until the lesson list
// is final.
import type { LessonIntroState } from './LessonIntroScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-11',
			state: { header: { title: 's10.l1' } } satisfies LessonIntroState,
			leads: { onClose: 'scr-10a', onStart: 'scr-12a' }
		},
		{
			// A lesson with no camera step: no camera tips (FR-48).
			mockup: 'scr-11-nocamera',
			state: { header: { title: 's10.l1', noCamera: true } } satisfies LessonIntroState,
			leads: { onClose: 'scr-10a', onStart: 'scr-12a' }
		}
	]
} as const;
