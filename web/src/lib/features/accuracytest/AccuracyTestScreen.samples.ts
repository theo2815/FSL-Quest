// The gallery's sample states of SCR-43 Test mode (never imported by the app). A study gallery build only (S3-20b):
// elsewhere the study wall stubs this file. The signs are stand-in labels and the counts are samples.
import type { AccuracyTestState } from './AccuracyTestScreen.state.ts';

const signs = [
	{ id: 'sign-a', label: 'Sign A', chosen: true },
	{ id: 'sign-b', label: 'Sign B', chosen: false }
];
const lines = [
	{ sign: 'sign-a', correct: { matched: 4, notMatched: 1, cantSee: 0 }, wrong: { matched: 0, notMatched: 3, cantSee: 1 } },
	{ sign: 'sign-b', correct: { matched: 2, notMatched: 0, cantSee: 1 }, wrong: { matched: 1, notMatched: 2, cantSee: 0 } }
];
const leads = { onBack: 'scr-43a', onPickSign: 'scr-43a', onIntent: 'scr-43a', onTry: 'scr-43b', onSave: 'scr-43c', onClear: 'scr-43a' };

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-43a', state: { view: 'idle', signs, intent: 'correct', lines: [] } satisfies AccuracyTestState, leads },
		{ mockup: 'scr-43b', state: { view: 'trying', signs, intent: 'correct', lines } satisfies AccuracyTestState, leads },
		{
			mockup: 'scr-43c',
			state: { view: 'result', signs, intent: 'correct', outcome: 'matched', lines, savedName: 'accuracy-2026-12-07.json' } satisfies AccuracyTestState,
			leads
		},
		{ mockup: 'scr-43-cantsee', state: { view: 'result', signs, intent: 'wrong', outcome: 'cant-see', lines } satisfies AccuracyTestState, leads },
		{ mockup: 'scr-43-problem', state: { view: 'problem', signs, intent: 'correct', lines } satisfies AccuracyTestState, leads }
	]
} as const;
