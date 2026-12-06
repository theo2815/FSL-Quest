// The first-open holder (S2-19; F-010, F-018, F-025; FR-01, FR-15, FR-16): a first open goes to the language choice,
// then Welcome, then Home; every later open goes straight to Home. S2 has no account, so Welcome offers no log in
// (audit answer 3).
import { firstOpenDone, loadSettings, markFirstOpen, setTextLang } from '#lib/data/settings.svelte.ts';
import type { LanguageEvents, LanguageState } from './LanguageScreen.state.ts';
import type { WelcomeEvents, WelcomeState } from './WelcomeScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type OnboardingDeps = { online: () => boolean; nav: { home(replace?: boolean): void; language(): void; welcome(): void } };

export function createOnboardingHolder(d: OnboardingDeps): {
	start(): Promise<void>;
	language: { state: LanguageState; events: LanguageEvents };
	welcome: { readonly state: WelcomeState; events: WelcomeEvents };
} {
	return {
		async start() {
			await loadSettings();
			if (firstOpenDone()) d.nav.home(true);
			else d.nav.language();
		},
		language: {
			state: {},
			events: {
				onPick(l) {
					setTextLang(l);
					d.nav.welcome();
				}
			}
		},
		welcome: {
			get state() {
				return { offline: !d.online() };
			},
			events: {
				onStart() {
					markFirstOpen();
					d.nav.home(true);
				}
			}
		}
	};
}
