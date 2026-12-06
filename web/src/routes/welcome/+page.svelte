<script lang="ts">
	// SCR-02 at its own address (S2-19, F-010): "Start learning" as a guest; no log in until accounts exist (S4).
	import { createOnboardingHolder } from '#lib/features/onboarding/onboarding.holder.svelte.ts';
	import WelcomeScreen from '#lib/features/onboarding/WelcomeScreen.svelte';
	import { getDeps } from '../wiring.ts';

	const { welcome } = createOnboardingHolder(getDeps());
</script>

<WelcomeScreen state={welcome.state} {...welcome.events} />
