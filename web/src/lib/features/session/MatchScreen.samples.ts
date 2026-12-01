// The gallery's sample state of SCR-14 (never imported by the app): a right pair, a chosen sign waiting for its
// letter, and a pair that does not match. The signs and letters are samples until the lesson content exists.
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
			leads: { onClose: 'scr-10a', onPick: 'scr-15b' }
		}
	]
} as const;
