// The gallery's sample states of SCR-91 (never imported by the app). The class is a sample. The results are U9b: they
// lead nowhere yet.
import type { ClassSettingsState } from './ClassSettingsScreen.state.ts';

const leads = {
	onBack: 'scr-71a',
	onLeaderboard: 'scr-91b',
	onOpenLeaderboard: 'scr-59a',
	onCodeTools: 'scr-74a',
	onWork: 'scr-73b',
	onStudents: 'scr-75a',
	onResults: null,
	onPractice: 'scr-36',
	onProgress: 'scr-35a',
	onSettings: 'scr-70'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-91a', state: { className: 'Grade 9 FSL Club', leaderboard: true } satisfies ClassSettingsState, leads },
		{
			mockup: 'scr-91b',
			state: { className: 'Grade 9 FSL Club', leaderboard: false } satisfies ClassSettingsState,
			leads: { ...leads, onLeaderboard: 'scr-91a' }
		}
	]
} as const;
