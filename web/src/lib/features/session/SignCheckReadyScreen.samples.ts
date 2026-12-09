// The gallery's sample states of SCR-19, and of SCR-27, SCR-30, SCR-56 and SCR-62 (never imported by the app). The
// sign and the counts are samples until the lesson content exists.
import { t } from '#lib/data/text.svelte.ts';
import type { SignCheckReadyState } from './SignCheckReadyScreen.state.ts';

const sign = (l: 'a' | 'b' | 'c' | 'k') => ({ id: `sign-${l}`, word: t(`letter.${l}` as const) });

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-19',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count: { n: 1, total: 3 },
					sign: sign('a'),
					tries: { n: 1, total: 3 },
					handsSeen: false
				} satisfies SignCheckReadyState;
			},
			leads: { onClose: 'scr-10a', onStart: 'scr-20a', onSkip: 'scr-23' }
		},
		{
			mockup: 'scr-19b',
			get state() {
				return {
					header: { title: 's10.l1', part: 2 },
					count: { n: 1, total: 3 },
					sign: sign('a'),
					tries: { n: 1, total: 3 },
					handsSeen: true
				} satisfies SignCheckReadyState;
			},
			leads: { onClose: 'scr-10a', onStart: 'scr-20a', onSkip: 'scr-23' }
		},
		{
			// SCR-27: a Challenge item of 3 signs in a row, each checked on its own (FR-34).
			mockup: 'scr-27b',
			get state() {
				return {
					header: { title: 's10.challenge', run: 'challenge' },
					count: { n: 4, total: 10 },
					sign: sign('a'),
					tries: { n: 1, total: 3 },
					handsSeen: false,
					row: [
						{ id: 'sign-a', sign: t('letter.a'), mark: 'up-next' },
						{ id: 'sign-b', sign: t('letter.b'), mark: 'up-next' },
						{ id: 'sign-c', sign: t('letter.c'), mark: 'up-next' }
					]
				} satisfies SignCheckReadyState;
			},
			leads: { onClose: 'scr-10b', onStart: 'scr-27c', onSkip: 'scr-28b' }
		},
		{
			// SCR-30: a Final Quest camera item; the skip says first that it counts as not passed (FR-38).
			mockup: 'scr-30a',
			get state() {
				return {
					header: { title: 'fq.name', run: 'final' },
					count: { n: 12, total: 20 },
					sign: sign('k'),
					tries: { n: 1, total: 3 },
					handsSeen: false
				} satisfies SignCheckReadyState;
			},
			leads: { onClose: 'scr-10b', onStart: 'scr-30b', onSkip: 'scr-30b' }
		},
		{
			// SCR-56: an exam camera item: the countdown, 3 tries, no character; the skip is saved as Skipped (camera).
			mockup: 'scr-56b',
			get state() {
				return {
					header: { title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left: 665, limit: 1200 } },
					count: { n: 4, total: 10 },
					sign: sign('a'),
					tries: { n: 1, total: 3 },
					handsSeen: false
				} satisfies SignCheckReadyState;
			},
			leads: { onClose: 'scr-56h', onStart: 'scr-56c', onSkip: 'scr-56g' }
		},
		{
			// SCR-62: the one exam item the teacher allowed again (FR-100); no timer. My results (SCR-61) comes with UB-46.
			mockup: 'scr-62',
			get state() {
				return {
					header: { title: { typed: 'Alphabet Check 1' }, run: 'redo' },
					count: { n: 5, total: 10 },
					sign: sign('c'),
					tries: { n: 1, total: 3 },
					handsSeen: false
				} satisfies SignCheckReadyState;
			},
			leads: { onClose: null, onStart: null, onSkip: null }
		}
	]
} as const;
