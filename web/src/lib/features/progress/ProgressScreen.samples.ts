// The gallery's sample states of SCR-35 (never imported by the app). The numbers are samples. Each `state` is a getter,
// so the gallery's language switch reaches the next step's name.
import { t } from '#lib/data/text.svelte.ts';
import type { ProgressState } from './ProgressScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-35a',
			get state() {
				return {
					offline: false,
					backup: 'backed-up',
					next: { id: 'lesson-everyday-2', name: t('s09b.next.name'), started: true },
					done: {
						stars: { n: 14, total: 36 },
						points: 320,
						badges: { n: 2, total: 6 },
						courses: [
							{ id: 'alphabet', percent: 100, status: 'completed' },
							{ id: 'everyday', percent: 40, status: 'in-progress' },
							{ id: 'school', percent: 0, status: 'not-started' },
							{ id: 'health', percent: 0, status: 'not-started' }
						],
						badgeList: [
							{ id: 'first', earned: true },
							{ id: 'alpha', earned: true },
							{ id: 'perfect', earned: false },
							{ id: 'camera', earned: false },
							{ id: 'health', earned: false },
							{ id: 'quest', earned: false }
						]
					}
				} satisfies ProgressState;
			},
			leads: { onOpenCourse: 'scr-10b', onCertificate: 'scr-32', onNext: 'scr-10b', onHome: 'scr-09b', onPractice: 'scr-36', onSettings: 'scr-38a' }
		},
		{
			mockup: 'scr-35b',
			get state() {
				return {
					offline: false,
					backup: 'on-phone',
					next: { id: 'lesson-alphabet-1', name: t('s09.next.name'), started: false }
				} satisfies ProgressState;
			},
			leads: { onOpenCourse: null, onCertificate: null, onNext: 'scr-10a', onHome: 'scr-09a', onPractice: 'scr-36b', onSettings: 'scr-38b' }
		},
		{
			// F-067: all four courses done, so there is no next step and the side says so instead.
			mockup: 'scr-35-done',
			get state() {
				return {
					offline: false,
					backup: 'on-phone',
					done: {
						stars: { n: 30, total: 36 },
						points: 1240,
						badges: { n: 5, total: 6 },
						courses: [
							{ id: 'alphabet', percent: 100, status: 'completed' },
							{ id: 'everyday', percent: 100, status: 'completed' },
							{ id: 'school', percent: 100, status: 'completed' },
							{ id: 'health', percent: 100, status: 'completed' }
						],
						badgeList: [
							{ id: 'first', earned: true },
							{ id: 'alpha', earned: true },
							{ id: 'perfect', earned: true },
							{ id: 'camera', earned: false },
							{ id: 'health', earned: true },
							{ id: 'quest', earned: true }
						]
					}
				} satisfies ProgressState;
			},
			leads: { onOpenCourse: 'scr-10-done', onCertificate: null, onNext: null, onHome: 'scr-09-done', onPractice: 'scr-36b', onSettings: 'scr-38b' }
		}
	]
} as const;
