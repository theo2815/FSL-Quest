// The gallery's sample states of SCR-79 (never imported by the app). The lesson name, the note and the dates are samples.
import type { LessonDetailsState } from './LessonDetailsScreen.state.ts';

const leads = { onBack: 'scr-78a', onMove: null, onPublish: 'scr-73b', onSaveDraft: 'scr-73b', onSave: 'scr-73b', onUnpublish: 'scr-79d' } as const;
const lesson = {
	name: 'Greetings',
	signs: ['sg.hello', 'sg.morning', 's12b.word', 'sg.bye'],
	note: 'Practise these 4 signs before our class on Friday.',
	due: '2026-12-05'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-79a', state: { status: 'new', ...lesson, signs: [...lesson.signs], results: 0 } satisfies LessonDetailsState, leads },
		{
			mockup: 'scr-79b',
			state: { status: 'published', ...lesson, signs: [...lesson.signs], results: 3 } satisfies LessonDetailsState,
			leads: { ...leads, onBack: 'scr-73b' }
		},
		{
			mockup: 'scr-79c',
			state: { status: 'offline', ...lesson, signs: [...lesson.signs], results: 0 } satisfies LessonDetailsState,
			leads: { ...leads, onPublish: null, onSaveDraft: null }
		}
	]
} as const;
