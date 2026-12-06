// The gallery's sample states of SCR-36 (never imported by the app). The lessons and their stars are samples. Each
// `state` is a getter, so the gallery's language switch reaches the lesson names.
import { t } from '#lib/data/text.svelte.ts';
import type { PracticeState } from './PracticeScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-36',
			get state() {
				return {
					offline: false,
					backup: 'backed-up',
					mistakes: 5,
					lessons: [
						{ id: 'lesson-1', name: t('s36.r1'), stars: 3 },
						{ id: 'lesson-2', name: t('s36.r2'), stars: 2 },
						{ id: 'lesson-3', name: t('s36.r3'), stars: 1 }
					],
					someLocked: true
				} satisfies PracticeState;
			},
			leads: { onReview: 'scr-37', onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09b', onProgress: 'scr-35a', onSettings: 'scr-38a' }
		},
		{
			mockup: 'scr-36b',
			get state() {
				return {
					offline: false,
					backup: 'on-phone',
					mistakes: 0,
					lessons: [{ id: 'lesson-1', name: t('s36.r1'), stars: 2 }],
					someLocked: false
				} satisfies PracticeState;
			},
			leads: { onReview: null, onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09a', onProgress: 'scr-35b', onSettings: 'scr-38b' }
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
					someLocked: true
				} satisfies PracticeState;
			},
			leads: { onReview: null, onShuffle: 'scr-37', onReplay: 'scr-12a', onHome: 'scr-09a', onProgress: 'scr-35b', onSettings: 'scr-38b' }
		}
	]
} as const;
