// The gallery's sample states of SCR-15 (never imported by the app). The counts, stars and points are samples.
import type { QuizResultState } from './QuizResultScreen.state.ts';

const header = { title: 's10.l1' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-15a',
			state: { header, right: 2, total: 5, need: 3 } satisfies QuizResultState,
			leads: { onClose: 'scr-10a', onRetry: 'scr-13a', onReview: 'scr-12a', onGo: null }
		},
		{
			mockup: 'scr-15b',
			state: { header, right: 4, total: 5, need: 3, passed: { stars: 2, points: 40 } } satisfies QuizResultState,
			leads: { onClose: 'scr-10a', onRetry: null, onReview: null, onGo: 'scr-16' }
		},
		{
			// Passed in a lesson with no camera step: Continue goes on to the results (FR-48).
			mockup: 'scr-15-nocamera',
			state: {
				header: { ...header, noCamera: true },
				right: 4,
				total: 5,
				need: 3,
				passed: { stars: 2, points: 40 }
			} satisfies QuizResultState,
			leads: { onClose: 'scr-10a', onRetry: null, onReview: null, onGo: 'scr-24-nocamera' }
		},
		{
			// Passed on a replay: no points line (FR-56).
			mockup: 'scr-15-replay',
			state: { header, right: 5, total: 5, need: 3, passed: { stars: 3 } } satisfies QuizResultState,
			leads: { onClose: 'scr-10a', onRetry: null, onReview: null, onGo: 'scr-16' }
		},
		{
			// SCR-37: the end of a practice set, no stars and no points (FR-69, F-037, F-048).
			mockup: 'scr-37-end',
			state: { header: { title: 's31b.review', run: 'practice' }, right: 4, total: 5, need: 3, practice: { cleared: 3, left: 2 } } satisfies QuizResultState,
			leads: { onClose: 'scr-36', onRetry: null, onReview: null, onGo: null, onPracticeList: 'scr-36' }
		}
	]
} as const;
