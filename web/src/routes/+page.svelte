<script lang="ts">
	// The start page (S2-19; F-010, F-018): a first open goes on to the language choice, then Welcome. After the first
	// open it is Home.
	import { onMount } from 'svelte';
	import { firstOpenDone } from '#lib/data/settings.svelte.ts';
	import { t } from '#lib/data/text.svelte.ts';
	import { createOnboardingHolder } from '#lib/features/onboarding/onboarding.holder.svelte.ts';
	import Icon from '#lib/ui/Icon.svelte';
	import Loading from '#lib/ui/Loading.svelte';
	import { getDeps } from './wiring.ts';

	onMount(() => void createOnboardingHolder(getDeps()).start());
</script>

<svelte:head>
	<title>{t('brand')}</title>
</svelte:head>

<main>
	{#if firstOpenDone()}
		<!-- shortcut: the name and one line stand in for Home; S2-21 gives Home its own address and drops this -->
		<Icon name="tree-palm" />
		<h1>{t('brand')}</h1>
		<p>{t('s02.lead')}</p>
	{:else}
		<Loading text={t('brand')} />
	{/if}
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
	h1 {
		margin: 0;
		font-family: var(--font-display);
		font-size: var(--text-3xl);
		line-height: var(--leading-tight);
		font-weight: var(--weight-body);
		color: var(--c-text);
	}
	p {
		margin: 0;
		font-size: var(--text-lg);
		color: var(--c-text);
	}
</style>
