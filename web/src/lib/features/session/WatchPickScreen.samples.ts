// The gallery's sample states of SCR-13, and of SCR-27, SCR-37 and SCR-56 (never imported by the app). The question
// and its letters are samples until the lesson content exists.
import { t } from '#lib/data/text.svelte.ts';
import type { WatchPickState } from './WatchPickScreen.state.ts';

type Letter = 'a' | 'b' | 'c' | 'd' | 'e';
type Mark = 'right' | 'miss' | 'answer';
/** The letters as options, each with its mark if it has one. */
const options = (letters: Letter[], marks: Partial<Record<Letter, Mark>> = {}) =>
	letters.map((l) => ({ id: `sign-${l}`, label: t(`letter.${l}` as const), ...(marks[l] && { mark: marks[l] }) }));
const abcd: Letter[] = ['a', 'b', 'c', 'd'];
const header = { title: 's10.l1', part: 1 } as const;
const count = { n: 1, total: 5 };
// An exam of 20 minutes with the teacher's title; the seconds left are a fixed sample value.
const exam = (left: number) => ({ title: { typed: 'Alphabet Check 1' }, run: 'exam', timer: { left, limit: 1200 } }) as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-13a',
			get state() {
				return { header, count, options: options(abcd) } satisfies WatchPickState;
			},
			leads: { onClose: 'scr-10a', onPick: 'scr-13b', onNext: null }
		},
		{
			mockup: 'scr-13b',
			get state() {
				return {
					header,
					count,
					options: options(abcd, { b: 'right' }),
					result: { right: true, answer: t('letter.b') }
				} satisfies WatchPickState;
			},
			leads: { onClose: 'scr-10a', onPick: null, onNext: 'scr-14' }
		},
		{
			mockup: 'scr-13c',
			get state() {
				return {
					header,
					count,
					options: options(abcd, { b: 'answer', d: 'miss' }),
					result: { right: false, answer: t('letter.b') }
				} satisfies WatchPickState;
			},
			leads: { onClose: 'scr-10a', onPick: null, onNext: 'scr-14' }
		},
		{
			// SCR-27: the same screen as a Challenge item (FR-34, FR-128).
			mockup: 'scr-27a',
			get state() {
				return {
					header: { title: 's10.challenge', run: 'challenge' },
					count: { n: 3, total: 10 },
					options: options(abcd)
				} satisfies WatchPickState;
			},
			leads: { onClose: 'scr-10b', onPick: null, onNext: null }
		},
		{
			// SCR-37: the same screen in a practice set, "Review my mistakes" (FR-67, FR-69).
			mockup: 'scr-37',
			get state() {
				return {
					header: { title: 's31b.review', run: 'practice' },
					count: { n: 2, total: 5 },
					options: options(['b', 'c', 'd', 'e'])
				} satisfies WatchPickState;
			},
			leads: { onClose: 'scr-36', onPick: null, onNext: null }
		},
		{
			// SCR-56: the same screen as an exam item, with the countdown and no character (FR-98, NFR-41).
			mockup: 'scr-56a',
			get state() {
				return { header: exam(760), count: { n: 3, total: 10 }, options: options(abcd) } satisfies WatchPickState;
			},
			leads: { onClose: 'scr-56h', onPick: 'scr-56i', onNext: null }
		},
		{
			// SCR-56: the answer tapped shows as chosen, with no right or wrong; Next goes on (NFR-41).
			mockup: 'scr-56i',
			get state() {
				return { header: exam(742), count: { n: 3, total: 10 }, options: options(abcd), chosen: 1 } satisfies WatchPickState;
			},
			leads: { onClose: 'scr-56h', onPick: null, onNext: 'scr-56b' }
		},
		{
			// SCR-56: reopened offline in the last minute; the timer kept running (NFR-41, NFR-42, FR-98).
			mockup: 'scr-56g',
			get state() {
				return {
					header: { ...exam(58), offline: true },
					count: { n: 7, total: 10 },
					options: options(abcd),
					resumed: true
				} satisfies WatchPickState;
			},
			leads: { onClose: 'scr-56h', onPick: null, onNext: null }
		}
	]
} as const;
