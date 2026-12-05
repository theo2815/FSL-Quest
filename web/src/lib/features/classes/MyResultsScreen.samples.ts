// The gallery's sample states of SCR-61 (never imported by the app). The class, the work and its results are samples.
// Each `state` is a getter, so the gallery's language switch reaches it.
import { t } from '#lib/data/text.svelte.ts';
import type { MyResultsState } from './MyResultsScreen.state.ts';

const className = 'Grade 9 FSL Club';
const tabs = { onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-61a',
			get state() {
				return {
					className,
					leaderboard: true,
					results: [
						{
							kind: 'exam',
							title: 'Alphabet Check 1',
							attempts: 1,
							result: { n: 8, total: 10 },
							items: [
								{ n: 4, sign: { id: 'sign-a', word: t('letter.a') }, note: 'teacher-pass' },
								{ n: 5, sign: { id: 'sign-c', word: t('letter.c') }, note: 'redo' }
							]
						},
						{
							kind: 'exam',
							title: 'Letters Quiz',
							attempts: 2,
							result: { n: 9, total: 9 },
							out: 1,
							items: [{ n: 6, sign: { id: 'sign-e', word: t('letter.e') }, note: 'excused' }]
						},
						{ kind: 'lesson', title: 'Letters D to K', items: [{ sign: { id: 'sign-k', word: t('letter.k') }, note: 'flagged' }] },
						{ kind: 'lesson', title: 'Numbers 1 to 10', done: 'mastered', items: [] }
					]
				} satisfies MyResultsState;
			},
			leads: { onBack: 'scr-52', onWork: 'scr-53a', onLeaderboard: 'scr-59a', onRedo: 'scr-62', ...tabs }
		},
		{
			// No redo allowed (AF-39): no "Needs you" group and no redo line.
			mockup: 'scr-61c',
			get state() {
				return {
					className,
					leaderboard: true,
					results: [
						{
							kind: 'exam',
							title: 'Alphabet Check 1',
							attempts: 1,
							result: { n: 8, total: 10 },
							items: [{ n: 4, sign: { id: 'sign-a', word: t('letter.a') }, note: 'teacher-pass' }]
						},
						{ kind: 'lesson', title: 'Letters D to K', items: [{ sign: { id: 'sign-k', word: t('letter.k') }, note: 'flagged' }] }
					]
				} satisfies MyResultsState;
			},
			leads: { onBack: 'scr-52', onWork: 'scr-53a', onLeaderboard: 'scr-59a', onRedo: null, ...tabs }
		},
		{
			mockup: 'scr-61b',
			get state() {
				return { className, leaderboard: true, results: [] } satisfies MyResultsState;
			},
			leads: { onBack: 'scr-52', onWork: 'scr-53b', onLeaderboard: 'scr-59b', onRedo: null, ...tabs }
		}
	]
} as const;
