<script lang="ts">
	// The start page (S2-19; F-010, F-018): a first open goes on to the language choice, then Welcome. After the first
	// open it goes on to Home (/home).
	import { onMount } from 'svelte';
	import { t } from '#lib/data/text.svelte.ts';
	import { createOnboardingHolder } from '#lib/features/onboarding/onboarding.holder.svelte.ts';
	import Loading from '#lib/ui/Loading.svelte';
	import { getDeps } from './wiring.ts';

	onMount(() => void createOnboardingHolder(getDeps()).start());
</script>

<svelte:head>
	<title>{t('brand')}</title>
</svelte:head>

<main>
	<Loading text={t('brand')} />
</main>

<style>
	main {
		display: grid;
		justify-items: center;
		gap: var(--space-3);
		padding: var(--space-6) var(--space-4);
		max-inline-size: var(--measure);
		margin-inline: auto;
		text-align: center;
		color: var(--c-primary);
	}
</style>
