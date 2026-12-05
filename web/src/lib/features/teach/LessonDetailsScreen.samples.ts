// The gallery's sample states of SCR-79 (never imported by the app). The lesson name, the note and the dates are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { LessonDetailsState } from './LessonDetailsScreen.state.ts';

const leads = { onBack: 'scr-78a', onMove: null, onPublish: 'scr-73b', onSaveDraft: 'scr-73b', onSave: 'scr-73b', onUnpublish: 'scr-79d' } as const;
const lesson = () => ({
	name: 'Greetings',
	signs: [
		{ id: 'sign-hello', word: t('sg.hello') },
		{ id: 'sign-good-morning', word: t('sg.morning') },
		{ id: 'sign-thank-you', word: t('s12b.word') },
		{ id: 'sign-bye', word: t('sg.bye') }
	],
	note: 'Practise these 4 signs before our class on Friday.',
	due: '2026-12-05'
});

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-79a',
			get state() {
				return { status: 'new', ...lesson(), results: 0 } satisfies LessonDetailsState;
			},
			leads
		},
		{
			mockup: 'scr-79b',
			get state() {
				return { status: 'published', ...lesson(), results: 3 } satisfies LessonDetailsState;
			},
			leads: { ...leads, onBack: 'scr-73b' }
		},
		{
			mockup: 'scr-79c',
			get state() {
				return { status: 'offline', ...lesson(), results: 0 } satisfies LessonDetailsState;
			},
			leads: { ...leads, onPublish: null, onSaveDraft: null }
		}
	]
} as const;
