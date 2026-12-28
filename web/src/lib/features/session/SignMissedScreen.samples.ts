// The gallery's sample states of SCR-22 (never imported by the app). The sign, the counts and the hint are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { SignMissedState } from './SignMissedScreen.state.ts';

const count = { n: 1, total: 3 };
const leads = { onClose: 'scr-10a', onSkip: 'scr-23' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-22a',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count,
					sign: { id: 'sign-a', word: t('letter.a') },
					tries: { n: 2, total: 3 },
					hint: 'slower'
				} satisfies SignMissedState;
			},
			leads: { ...leads, onTryAgain: 'scr-20a' }
		},
		{
			mockup: 'scr-22b',
			get state() {
				return {
					header: { title: 's10.l1', cameraOff: true },
					count,
					sign: { id: 'sign-a', word: t('letter.a') },
					replay: true
				} satisfies SignMissedState;
			},
			leads: { ...leads, onTryAgain: 'scr-19' }
		},
		{
			mockup: 'scr-22c',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count,
					sign: { id: 'sign-a', word: t('letter.a') },
					tries: { n: 2, total: 3 },
					hint: 'light'
				} satisfies SignMissedState;
			},
			leads: { ...leads, onTryAgain: 'scr-20a' }
		},
		{
			mockup: 'scr-22d',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count,
					sign: { id: 'sign-a', word: t('letter.a') },
					tries: { n: 2, total: 3 },
					hint: 'distance'
				} satisfies SignMissedState;
			},
			leads: { ...leads, onTryAgain: 'scr-20a' }
		},
		{
			mockup: 'scr-22e',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count,
					sign: { id: 'sign-a', word: t('letter.a') },
					tries: { n: 3, total: 3 },
					hint: 'slower',
					only: 'skip'
				} satisfies SignMissedState;
			},
			leads: { ...leads, onTryAgain: null }
		},
		{
			mockup: 'scr-22f',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count,
					sign: { id: 'sign-a', word: t('letter.a') },
					tries: { n: 2, total: 3 },
					hint: 'move'
				} satisfies SignMissedState;
			},
			leads: { ...leads, onTryAgain: 'scr-20a' }
		}
	]
} as const;
