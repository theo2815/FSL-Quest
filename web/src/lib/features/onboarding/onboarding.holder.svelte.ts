// The first-open holder (S2-19; F-010, F-018, F-025; FR-01, FR-15, FR-16): a first open goes to the language choice,
// then Welcome, then Home; every later open goes straight to Home. S2 has no account, so Welcome offers no log in
// (audit answer 3).
import { firstOpenDone, loadSettings, markFirstOpen, setTextLang } from '#lib/data/settings.svelte.ts';
import type { LanguageEvents, LanguageState } from './LanguageScreen.state.ts';
import type { WelcomeEvents, WelcomeState } from './WelcomeScreen.state.ts';

/** What the holder needs of the app's wiring (routes/wiring.ts gives it; a feature cannot import a route). */
export type OnboardingDeps = { nav: { home(replace?: boolean): void; language(): void; welcome(): void } };

export function createOnboardingHolder(d: OnboardingDeps): {
	start(): Promise<void>;
	language: { state: LanguageState; events: LanguageEvents };
	welcome: { state: WelcomeState; events: WelcomeEvents };
} {
	return {
		async start() {
			// Marked on this page already: a read that misses a refused write must not send the guest back.
			const marked = firstOpenDone();
			await loadSettings();
			if (marked || firstOpenDone()) d.nav.home(true);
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
			// Never offline: that state only says Log in needs the internet, and S2 has no Log in (as SCR-33, audit answer 3).
			state: { offline: false },
			events: {
				onStart() {
					markFirstOpen();
					d.nav.home(true);
				}
			}
		}
	};
}
