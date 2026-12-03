// The gallery's sample states of SCR-59 (never imported by the app). The class, the names and the points are samples.
import type { LeaderboardState } from './LeaderboardScreen.state.ts';

const className = 'Grade 9 FSL Club';
const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-59a',
			state: {
				className,
				board: [
					{ name: 'Maria S.', points: 180 },
					{ name: 'Jun P.', points: 150 },
					{ name: 'Ana R.', points: 120, you: true },
					{ name: 'Leo D.', points: 90 },
					{ name: 'Bea M.', points: 60 }
				]
			} satisfies LeaderboardState,
			leads: { onBack: 'scr-52', onWork: 'scr-53a', onResults: 'scr-61a', ...tabs }
		},
		{
			// A long board (AF-39): the student's own row far down the list, with its points to the next place.
			mockup: 'scr-59c',
			state: {
				className,
				board: [
					{ name: 'Maria S.', points: 300 },
					{ name: 'Jun P.', points: 285 },
					{ name: 'Carlo M.', points: 270 },
					{ name: 'Bea M.', points: 255 },
					{ name: 'Leo D.', points: 240 },
					{ name: 'Rica T.', points: 225 },
					{ name: 'Paolo G.', points: 210 },
					{ name: 'Joy C.', points: 195 },
					{ name: 'Mark V.', points: 180 },
					{ name: 'Liza F.', points: 165 },
					{ name: 'Nico B.', points: 150 },
					{ name: 'Ana R.', points: 135, you: true },
					{ name: 'Ella Q.', points: 120 },
					{ name: 'Ben O.', points: 105 },
					{ name: 'Tess L.', points: 90 },
					{ name: 'Gab N.', points: 75 },
					{ name: 'Kim A.', points: 60 },
					{ name: 'Rey E.', points: 45 },
					{ name: 'Dina H.', points: 30 },
					{ name: 'Sam U.', points: 15 }
				]
			} satisfies LeaderboardState,
			leads: { onBack: 'scr-52', onWork: 'scr-53a', onResults: 'scr-61a', ...tabs }
		},
		{
			mockup: 'scr-59b',
			state: { className, board: [] } satisfies LeaderboardState,
			leads: { onBack: 'scr-52', onWork: 'scr-53b', onResults: 'scr-61b', ...tabs }
		}
	]
} as const;
