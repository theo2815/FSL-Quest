// The gallery's sample state of SCR-19 (never imported by the app). The sign and the counts are samples until the
// lesson content exists.
import type { SignCheckReadyState } from './SignCheckReadyScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-19',
			state: {
				header: { title: 's10.l1', part: 2 },
				count: { n: 1, total: 3 },
				sign: 'letter.a',
				tries: { n: 1, total: 3 }
			} satisfies SignCheckReadyState,
			leads: { onClose: 'scr-10a', onStart: 'scr-20a', onSkip: 'scr-23' }
		},
		{
			// SCR-27: a Challenge item of 3 signs in a row, each checked on its own (FR-34).
			mockup: 'scr-27b',
			state: {
				header: { title: 's10.challenge', run: 'challenge' },
				count: { n: 4, total: 10 },
				sign: 'letter.a',
				tries: { n: 1, total: 3 },
				row: [
					{ sign: 'letter.a', mark: 'up-next' },
					{ sign: 'letter.b', mark: 'up-next' },
					{ sign: 'letter.c', mark: 'up-next' }
				]
			} satisfies SignCheckReadyState,
			leads: { onClose: 'scr-10b', onStart: 'scr-27c', onSkip: 'scr-28b' }
		},
		{
			// SCR-30: a Final Quest camera item; the skip says first that it counts as not passed (FR-38).
			mockup: 'scr-30a',
			state: {
				header: { title: 'fq.name', run: 'final' },
				count: { n: 12, total: 20 },
				sign: 'letter.k',
				tries: { n: 1, total: 3 }
			} satisfies SignCheckReadyState,
			leads: { onClose: 'scr-10b', onStart: 'scr-30b', onSkip: 'scr-30b' }
		}
	]
} as const;
