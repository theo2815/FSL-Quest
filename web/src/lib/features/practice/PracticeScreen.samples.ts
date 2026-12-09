// The gallery's sample states of SCR-36 (never imported by the app). The lessons and their stars are samples. Each
// `state` is a getter, so the gallery's language switch reaches the lesson names.
import { t } from '#lib/data/text.svelte.ts';
import type { PracticeState } from './PracticeScreen.state.ts';

// SCR-36 with mistakes and three played lessons; scr-36-later adds the Sign Check later list to it.
const practiced = () =>
	({
		offline: false,
		backup: 'backed-up',
		mistakes: 5,
		lessons: [
			{ id: 'lesson-1', name: t('s36.r1'), stars: 3 },
			{ id: 'lesson-2', name: t('s36.r2'), stars: 2 },
			{ id: 'lesson-3', name: t('s36.r3'), stars: 1 }
		],
		someLocked: true,
		signCheck: []
	}) satisfies PracticeState;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-36',
			get state() {
				return practiced();
			},
			leads: { onReview: 'scr-37', onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09b', onProgress: 'scr-35a', onSettings: 'scr-38a', onSignCheckLater: null }
		},
		{
			// FR-134 (S3-14b): Lesson 1's quiz is passed and its Sign Check is not, so it waits under "Sign Check for later".
			mockup: 'scr-36-later',
			get state() {
				return { ...practiced(), signCheck: [{ id: 'lesson-1', name: t('s36.r1') }] } satisfies PracticeState;
			},
			leads: { onReview: 'scr-37', onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09b', onProgress: 'scr-35a', onSettings: 'scr-38a', onSignCheckLater: 'scr-19' }
		},
		{
			mockup: 'scr-36b',
			get state() {
				return {
					offline: false,
					backup: 'on-phone',
					mistakes: 0,
					lessons: [{ id: 'lesson-1', name: t('s36.r1'), stars: 2 }],
					someLocked: false,
					signCheck: []
				} satisfies PracticeState;
			},
			leads: { onReview: null, onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09a', onProgress: 'scr-35b', onSettings: 'scr-38b', onSignCheckLater: null }
		},
		{
			// A fresh guest (F-023): Lesson 1 is open and not played yet; the other lessons are locked.
			mockup: 'scr-36-unplayed',
			get state() {
				return {
					offline: false,
					backup: 'on-phone',
					mistakes: 0,
					lessons: [{ id: 'lesson-1', name: t('s36.r1') }],
					someLocked: true,
					signCheck: []
				} satisfies PracticeState;
			},
			leads: { onReview: null, onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09a', onProgress: 'scr-35b', onSettings: 'scr-38b', onSignCheckLater: null }
		}
	]
} as const;
