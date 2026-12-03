// The gallery's sample states of SCR-61 (never imported by the app). The class, the work and its results are samples.
// The signs are letters, the only sign names the text holds until the content files come (S2).
import type { MyResultsState } from './MyResultsScreen.state.ts';

const className = 'Grade 9 FSL Club';
const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-61a',
			state: {
				className,
				leaderboard: true,
				results: [
					{
						kind: 'exam',
						title: 'Alphabet Check 1',
						attempts: 1,
						result: { n: 8, total: 10 },
						items: [
							{ n: 4, sign: 'letter.a', note: 'teacher-pass' },
							{ n: 5, sign: 'letter.c', note: 'redo' }
						]
					},
					{
						kind: 'exam',
						title: 'Letters Quiz',
						attempts: 2,
						result: { n: 9, total: 9 },
						out: 1,
						items: [{ n: 6, sign: 'letter.e', note: 'excused' }]
					},
					{ kind: 'lesson', title: 'Letters D to K', items: [{ sign: 'letter.k', note: 'flagged' }] },
					{ kind: 'lesson', title: 'Numbers 1 to 10', done: 'mastered', items: [] }
				]
			} satisfies MyResultsState,
			leads: { onBack: 'scr-52', onWork: 'scr-53a', onLeaderboard: 'scr-59a', onRedo: 'scr-62', ...tabs }
		},
		{
			// No redo allowed (AF-39): no "Needs you" group and no redo line.
			mockup: 'scr-61c',
			state: {
				className,
				leaderboard: true,
				results: [
					{
						kind: 'exam',
						title: 'Alphabet Check 1',
						attempts: 1,
						result: { n: 8, total: 10 },
						items: [{ n: 4, sign: 'letter.a', note: 'teacher-pass' }]
					},
					{ kind: 'lesson', title: 'Letters D to K', items: [{ sign: 'letter.k', note: 'flagged' }] }
				]
			} satisfies MyResultsState,
			leads: { onBack: 'scr-52', onWork: 'scr-53a', onLeaderboard: 'scr-59a', onRedo: null, ...tabs }
		},
		{
			mockup: 'scr-61b',
			state: { className, leaderboard: true, results: [] } satisfies MyResultsState,
			leads: { onBack: 'scr-52', onWork: 'scr-53b', onLeaderboard: 'scr-59b', onRedo: null, ...tabs }
		}
	]
} as const;
