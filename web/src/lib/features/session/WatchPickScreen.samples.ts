// The gallery's sample states of SCR-13, and of SCR-27, SCR-37 and SCR-56 (never imported by the app). The question
// and its letters are samples until the lesson content exists.
import type { WatchPickState } from './WatchPickScreen.state.ts';

const header = { title: 's10.l1', part: 1 } as const;
const count = { n: 1, total: 5 };
// An exam of 20 minutes with the teacher's title; the seconds left are a fixed sample value.
const exam = (left: number) => ({ title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left, limit: 1200 } }) as const;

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
		},
		{
			// SCR-56: the same screen as an exam item, with the countdown and no character (FR-98, NFR-41).
			mockup: 'scr-56a',
			state: {
				header: exam(760),
				count: { n: 3, total: 10 },
				options: [{ label: 'letter.a' }, { label: 'letter.b' }, { label: 'letter.c' }, { label: 'letter.d' }]
			} satisfies WatchPickState,
			leads: { onClose: 'scr-56h', onPick: 'scr-56i', onNext: null }
		},
		{
			// SCR-56: the answer tapped shows as chosen, with no right or wrong; Next goes on (NFR-41).
			mockup: 'scr-56i',
			state: {
				header: exam(742),
				count: { n: 3, total: 10 },
				options: [{ label: 'letter.a' }, { label: 'letter.b' }, { label: 'letter.c' }, { label: 'letter.d' }],
				chosen: 1
			} satisfies WatchPickState,
			leads: { onClose: 'scr-56h', onPick: null, onNext: 'scr-56b' }
		},
		{
			// SCR-56: reopened offline in the last minute; the timer kept running (NFR-41, NFR-42, FR-98).
			mockup: 'scr-56g',
			state: {
				header: { ...exam(58), offline: true },
				count: { n: 7, total: 10 },
				options: [{ label: 'letter.a' }, { label: 'letter.b' }, { label: 'letter.c' }, { label: 'letter.d' }],
				resumed: true
			} satisfies WatchPickState,
			leads: { onClose: 'scr-56h', onPick: null, onNext: null }
		}
	]
} as const;
