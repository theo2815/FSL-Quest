// The Settings holder (S2-19; F-018, F-025; FR-17, FR-18): a guest's settings. A new text language is stored and
// changes the words at once; nothing else is touched. S2 has no account, so there is no log in (audit answer 3).
import { setTextLang } from '#lib/data/settings.svelte.ts';
import { lang } from '#lib/data/text.svelte.ts';
import type { SettingsEvents, SettingsState } from './SettingsScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type SettingsDeps = { online: () => boolean; nav: { tab(to: 'home'): void; privacy(): void } };

export function createSettingsHolder(d: SettingsDeps): { readonly state: SettingsState; readonly events: SettingsEvents } {
	// A guest has no teacher mode or account until S4 and S5, so these rows never fire.
	const none = () => {};
	return {
		get state(): SettingsState {
			return { lang: lang(), offline: !d.online(), backup: 'on-phone', teacher: false, tip: false };
		},
		events: {
			onLang: setTextLang,
			onPrivacy: () => d.nav.privacy(),
			onHome: () => d.nav.tab('home'),
			// shortcut: Practice and Progress have no address yet; S2-25 points these two tabs at them
			onPractice: () => {},
			onProgress: () => {},
			onTeacher: none,
			onAccount: none,
			onCreateClass: none,
			onNotNow: none
		}
	};
}
