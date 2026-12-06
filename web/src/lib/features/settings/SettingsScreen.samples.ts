// The gallery's sample states of SCR-38 and SCR-70 (never imported by the app). The name is a sample.
import type { SettingsState } from './SettingsScreen.state.ts';

const loggedIn = { lang: 'en', offline: false, backup: 'backed-up', name: 'Ana Reyes', teacher: false, tip: false } satisfies SettingsState;
const tabs = { onHome: 'scr-09b', onPractice: 'scr-36', onProgress: 'scr-35a' } as const;
// A signed-in user reads the notice read-only (scr-03-read); the guest (scr-38b) gets the sign-up version (OS-15).
const none = { onLang: null, onTeacher: null, onAccount: null, onLogin: null, onPrivacy: 'scr-03-read', onCreateClass: null, onNotNow: null } as const;

export const samples = {
	marker: 'FSLQ-SAMPLE',
	list: [
		{ mockup: 'scr-38a', state: loggedIn, leads: { ...none, onTeacher: 'scr-70', onAccount: 'scr-39a', ...tabs } },
		{
			mockup: 'scr-38b',
			state: { lang: 'fil', offline: false, backup: 'on-phone', teacher: false, tip: false } satisfies SettingsState,
			leads: { ...none, onLogin: 'scr-03', onPrivacy: 'scr-03', onHome: 'scr-09a', onPractice: 'scr-36b', onProgress: 'scr-35b' }
		},
		{
			// S2 has no account: no log in button; the Privacy notice row opens the read-only notice (audit answer 3).
			mockup: 'scr-38-guest-no-login',
			state: { lang: 'en', offline: false, backup: 'on-phone', teacher: false, tip: false } satisfies SettingsState,
			leads: { onLang: null, onTeacher: null, onAccount: null, onPrivacy: 'scr-03-read', onCreateClass: null, onNotNow: null, onHome: 'scr-09a', onPractice: 'scr-36b', onProgress: 'scr-35b' }
		},
		{
			// SCR-70: teacher mode just switched on. "Create your first class" opens SCR-72, built by UB-52.
			mockup: 'scr-70',
			state: { ...loggedIn, teacher: true, tip: true } satisfies SettingsState,
			leads: { ...none, onTeacher: 'scr-38a', onAccount: 'scr-39a', onCreateClass: 'scr-72a', onNotNow: 'scr-38a', ...tabs }
		}
	]
} as const;
