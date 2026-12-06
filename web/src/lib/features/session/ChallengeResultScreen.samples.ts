// The gallery's sample states of SCR-28 (never imported by the app). The counts and points are samples.
import { t } from '#lib/data/text.svelte.ts';
import type { ChallengeResultState } from './ChallengeResultScreen.state.ts';

const header = { title: 's10.challenge', run: 'challenge' } as const;
const quiz = { n: 5, total: 6 };

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-28a',
			get state() {
				return {
					header,
					result: 'mastered',
					quiz,
					need: 4,
					close: false,
					camera: { passed: 4, skipped: 0, total: 4 },
					points: 90,
					opened: t('s29.title')
				} satisfies ChallengeResultState;
			},
			leads: { onClose: 'scr-10b', onContinue: 'scr-29a', onTryAgain: null, onMap: null }
		},
		{
			mockup: 'scr-28b',
			get state() {
				return {
					header,
					result: 'completed',
					quiz,
					need: 4,
					close: false,
					camera: { passed: 3, skipped: 1, total: 4 },
					points: 80,
					opened: t('s29.title')
				} satisfies ChallengeResultState;
			},
			leads: { onClose: 'scr-10b', onContinue: 'scr-29a', onTryAgain: 'scr-26', onMap: null }
		},
		{
			mockup: 'scr-28c',
			state: {
				header,
				result: 'not-completed',
				quiz: { n: 3, total: 6 },
				need: 4,
				close: true,
				camera: { passed: 0, skipped: 0, total: 4 }
			} satisfies ChallengeResultState,
			leads: { onClose: 'scr-10b', onContinue: null, onTryAgain: 'scr-26', onMap: 'scr-10b' }
		},
		{
			// Completed with no camera step: no camera fact, no "what makes it Mastered" line (FR-48).
			mockup: 'scr-28-nocamera',
			get state() {
				return {
					header: { ...header, noCamera: true },
					result: 'completed',
					quiz,
					need: 4,
					close: false,
					camera: { passed: 0, skipped: 0, total: 0 },
					points: 80,
					opened: t('s29.title')
				} satisfies ChallengeResultState;
			},
			leads: { onClose: 'scr-10b', onContinue: 'scr-29a', onTryAgain: 'scr-26', onMap: null }
		}
	]
} as const;
