// The gallery's sample states of SCR-19, and of SCR-27, SCR-30, SCR-56 and SCR-62 (never imported by the app). The
// sign and the counts are samples until the lesson content exists.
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
		},
		{
			// SCR-56: an exam camera item: the countdown, 3 tries, no character; the skip is saved as Skipped (camera).
			mockup: 'scr-56b',
			state: {
				header: { title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left: 665, limit: 1200 } },
				count: { n: 4, total: 10 },
				sign: 'letter.a',
				tries: { n: 1, total: 3 }
			} satisfies SignCheckReadyState,
			leads: { onClose: 'scr-56h', onStart: 'scr-56c', onSkip: 'scr-56g' }
		},
		{
			// SCR-62: the one exam item the teacher allowed again (FR-100); no timer. My results (SCR-61) comes with UB-46.
			mockup: 'scr-62',
			state: {
				header: { title: { typed: 'Alphabet Check 1' }, run: 'redo' },
				count: { n: 5, total: 10 },
				sign: 'letter.c',
				tries: { n: 1, total: 3 }
			} satisfies SignCheckReadyState,
			leads: { onClose: null, onStart: null, onSkip: null }
		}
	]
} as const;
