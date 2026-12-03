// The gallery's sample states of SCR-14 (never imported by the app): a right pair, a chosen sign waiting for its
// letter, and a pair that does not match; then every pair settled, with Next. The signs and letters are samples until the lesson content exists.
import type { MatchState } from './MatchScreen.state.ts';

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-14',
			state: {
				header: { title: 's10.l1', part: 1 },
				count: { n: 4, total: 5 },
				signs: [
					{ label: 'match.s1', mark: 'right' },
					{ label: 'match.s2', chosen: true },
					{ label: 'match.s3', mark: 'miss' }
				],
				meanings: [{ label: 'letter.c', mark: 'right' }, { label: 'letter.a' }, { label: 'letter.e', mark: 'miss' }]
			} satisfies MatchState,
			leads: { onClose: 'scr-10a', onPick: 'scr-14-settled', onNext: null }
		},
		{
			mockup: 'scr-14-settled',
			state: {
				header: { title: 's10.l1', part: 1 },
				count: { n: 4, total: 5 },
				signs: [
					{ label: 'match.s1', mark: 'right' },
					{ label: 'match.s2', mark: 'right' },
					{ label: 'match.s3', mark: 'right' }
				],
				meanings: [
					{ label: 'letter.c', mark: 'right' },
					{ label: 'letter.a', mark: 'right' },
					{ label: 'letter.e', mark: 'right' }
				]
			} satisfies MatchState,
			leads: { onClose: 'scr-10a', onPick: null, onNext: 'scr-15b' }
		}
	]
} as const;
