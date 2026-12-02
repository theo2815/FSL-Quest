// The gallery's sample states of SCR-53 (never imported by the app). The class, its work and the dates are samples.
// The leaderboard, my results and leaving open screens of UB-46, so they lead nowhere yet.
import type { ClassPageState } from './ClassPageScreen.state.ts';

const page = { className: 'Grade 9 FSL Club', teacher: 'Ms. Lea Cruz', offline: false, downloaded: true, leaderboard: true };
const leads = {
	onBack: 'scr-52',
	onOpenWork: 'scr-54a',
	onLeaderboard: null,
	onResults: null,
	onLeave: null,
	onPractice: 'scr-36',
	onProgress: 'scr-35a',
	onSettings: 'scr-38a'
} as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-53a',
			state: {
				...page,
				work: [
					{ kind: 'lesson', title: 'Greetings', status: 'not-started', date: 'Dec 5' },
					{ kind: 'assigned', course: 'everyday', lesson: 3, status: 'not-started', date: 'Dec 6' },
					{ kind: 'exam', title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM' },
					{ kind: 'lesson', title: 'Colors', status: 'late', date: 'Nov 30' },
					{ kind: 'lesson', title: 'Numbers 1 to 10', status: 'completed', date: 'Nov 28' }
				]
			} satisfies ClassPageState,
			leads
		},
		{ mockup: 'scr-53b', state: { ...page, work: [] } satisfies ClassPageState, leads },
		{
			mockup: 'scr-53c',
			state: {
				...page,
				offline: true,
				downloaded: false,
				work: [
					{ kind: 'lesson', title: 'Greetings', status: 'not-started', date: 'Dec 5' },
					{ kind: 'exam', title: 'Alphabet Check 1', status: 'not-open', date: 'Dec 8, 9:00 AM' }
				]
			} satisfies ClassPageState,
			leads
		}
	]
} as const;
