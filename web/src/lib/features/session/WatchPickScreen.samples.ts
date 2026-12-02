// The gallery's sample states of SCR-13 (never imported by the app). The question and its letters are samples until
// the lesson content exists.
import type { WatchPickState } from './WatchPickScreen.state.ts';

const header = { title: 's10.l1', part: 1 } as const;
const count = { n: 1, total: 5 };

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-13a',
			state: {
				header,
				count,
				options: [{ label: 'letter.a' }, { label: 'letter.b' }, { label: 'letter.c' }, { label: 'letter.d' }]
			} satisfies WatchPickState,
			leads: { onClose: 'scr-10a', onPick: 'scr-13b', onNext: null }
		},
		{
			mockup: 'scr-13b',
			state: {
				header,
				count,
				options: [{ label: 'letter.a' }, { label: 'letter.b', mark: 'right' }, { label: 'letter.c' }, { label: 'letter.d' }],
				result: { right: true, answer: 'letter.b' }
			} satisfies WatchPickState,
			leads: { onClose: 'scr-10a', onPick: null, onNext: 'scr-14' }
		},
		{
			mockup: 'scr-13c',
			state: {
				header,
				count,
				options: [
					{ label: 'letter.a' },
					{ label: 'letter.b', mark: 'answer' },
					{ label: 'letter.c' },
					{ label: 'letter.d', mark: 'miss' }
				],
				result: { right: false, answer: 'letter.b' }
			} satisfies WatchPickState,
			leads: { onClose: 'scr-10a', onPick: null, onNext: 'scr-14' }
		},
		{
			// SCR-27: the same screen as a Challenge item (FR-34, FR-128).
			mockup: 'scr-27a',
			state: {
				header: { title: 's10.challenge', run: 'challenge' },
				count: { n: 3, total: 10 },
				options: [{ label: 'letter.a' }, { label: 'letter.b' }, { label: 'letter.c' }, { label: 'letter.d' }]
			} satisfies WatchPickState,
			leads: { onClose: 'scr-10b', onPick: null, onNext: null }
		},
		{
			// SCR-37: the same screen in a practice set, "Review my mistakes" (FR-67, FR-69).
			mockup: 'scr-37',
			state: {
				header: { title: 's31b.review', run: 'practice' },
				count: { n: 2, total: 5 },
				options: [{ label: 'letter.b' }, { label: 'letter.c' }, { label: 'letter.d' }, { label: 'letter.e' }]
			} satisfies WatchPickState,
			leads: { onClose: 'scr-36', onPick: null, onNext: null }
		}
	]
} as const;
