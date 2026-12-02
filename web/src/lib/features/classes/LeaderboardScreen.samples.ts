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
			mockup: 'scr-59b',
			state: { className, board: [] } satisfies LeaderboardState,
			leads: { onBack: 'scr-52', onWork: 'scr-53b', onResults: 'scr-61b', ...tabs }
		}
	]
} as const;
