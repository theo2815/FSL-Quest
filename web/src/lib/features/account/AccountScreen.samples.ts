// The gallery's sample states of SCR-39, the account page (never imported by the app). The name is a sample.
import type { AccountState } from './AccountScreen.state.ts';

const tabs = { onHome: 'scr-09b', onPractice: 'scr-36', onProgress: 'scr-35a', onSettings: 'scr-38a' } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{
			mockup: 'scr-39a',
			state: { first: 'Ana', last: 'Reyes', offline: false, backup: 'backed-up' } satisfies AccountState,
			leads: { onBack: 'scr-38a', onSaveName: null, onLogOut: 'scr-39b', onPrivacy: 'scr-03-read', onDelete: 'scr-39d', ...tabs }
		},
		{
			mockup: 'scr-39e',
			state: { first: 'Ana', last: 'Reyes', offline: true, backup: 'waiting' } satisfies AccountState,
			leads: { onBack: 'scr-38a', onSaveName: null, onLogOut: 'scr-39c', onPrivacy: 'scr-03-read', onDelete: null, ...tabs }
		}
	]
} as const;
