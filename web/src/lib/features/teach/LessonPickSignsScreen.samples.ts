// The gallery's sample states of SCR-78 (never imported by the app). The search word is a sample.
import { t } from '#lib/data/text.svelte.ts';
import type { LessonPickSignsState } from './LessonPickSignsScreen.state.ts';

const leads = { onBack: 'scr-73b', onSearch: null, onPick: null, onNext: 'scr-79a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-78a',
			get state() {
				return {
					status: 'pick',
					search: '',
					courses: [
						{
							course: 'everyday',
							signs: [
								{ id: 'sign-hello', word: t('sg.hello') },
								{ id: 'sign-good-morning', word: t('sg.morning') },
								{ id: 'sign-good-afternoon', word: t('sg.afternoon') },
								{ id: 'sign-thank-you', word: t('s12b.word') },
								{ id: 'sign-bye', word: t('sg.bye') },
								{ id: 'sign-sorry', word: t('sg.sorry') }
							]
						},
						{
							course: 'school',
							signs: [
								{ id: 'sign-teacher', word: t('sg.teacher'), locked: true },
								{ id: 'sign-book', word: t('sg.book'), locked: true }
							]
						}
					],
					picked: [
						{ id: 'sign-hello', word: t('sg.hello') },
						{ id: 'sign-good-morning', word: t('sg.morning') },
						{ id: 'sign-thank-you', word: t('s12b.word') },
						{ id: 'sign-bye', word: t('sg.bye') }
					]
				} satisfies LessonPickSignsState;
			},
			leads
		},
		{
			mockup: 'scr-78b',
			get state() {
				return {
					status: 'few',
					search: '',
					courses: [
						{
							course: 'everyday',
							signs: [
								{ id: 'sign-hello', word: t('sg.hello') },
								{ id: 'sign-good-morning', word: t('sg.morning') },
								{ id: 'sign-good-afternoon', word: t('sg.afternoon') },
								{ id: 'sign-thank-you', word: t('s12b.word') }
							]
						}
					],
					picked: [
						{ id: 'sign-hello', word: t('sg.hello') },
						{ id: 'sign-good-morning', word: t('sg.morning') }
					]
				} satisfies LessonPickSignsState;
			},
			leads: { ...leads, onNext: null }
		},
		{
			mockup: 'scr-78c',
			get state() {
				return {
					status: 'full',
					search: '',
					courses: [
						{
							course: 'everyday',
							signs: [
								{ id: 'sign-hello', word: t('sg.hello') },
								{ id: 'sign-good-morning', word: t('sg.morning') },
								{ id: 'sign-good-afternoon', word: t('sg.afternoon') },
								{ id: 'sign-thank-you', word: t('s12b.word') },
								{ id: 'sign-bye', word: t('sg.bye') },
								{ id: 'sign-sorry', word: t('sg.sorry') },
								{ id: 'sign-please', word: t('sg.please') }
							]
						},
						{
							course: 'school',
							signs: [
								{ id: 'sign-teacher', word: t('sg.teacher'), locked: true },
								{ id: 'sign-book', word: t('sg.book'), locked: true }
							]
						}
					],
					picked: [
						{ id: 'sign-hello', word: t('sg.hello') },
						{ id: 'sign-good-morning', word: t('sg.morning') },
						{ id: 'sign-good-afternoon', word: t('sg.afternoon') },
						{ id: 'sign-thank-you', word: t('s12b.word') },
						{ id: 'sign-bye', word: t('sg.bye') },
						{ id: 'sign-sorry', word: t('sg.sorry') },
						{ id: 'sign-please', word: t('sg.please') },
						{ id: 'sign-teacher', word: t('sg.teacher') }
					]
				} satisfies LessonPickSignsState;
			},
			leads
		},
		{
			mockup: 'scr-78d',
			get state() {
				return {
					status: 'none',
					search: 'kalabaw',
					courses: [],
					picked: [
						{ id: 'sign-hello', word: t('sg.hello') },
						{ id: 'sign-good-morning', word: t('sg.morning') },
						{ id: 'sign-thank-you', word: t('s12b.word') },
						{ id: 'sign-bye', word: t('sg.bye') }
					]
				} satisfies LessonPickSignsState;
			},
			leads
		}
	]
} as const;
