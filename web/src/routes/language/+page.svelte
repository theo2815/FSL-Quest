<script lang="ts">
	// SCR-01 at its own address (S2-19, F-010): a first open's language choice.
	import { createOnboardingHolder } from '#lib/features/onboarding/onboarding.holder.svelte.ts';
	import LanguageScreen from '#lib/features/onboarding/LanguageScreen.svelte';
	import { getDeps } from '../wiring.ts';

	const { language } = createOnboardingHolder(getDeps());
</script>

<LanguageScreen {...language.events} />
