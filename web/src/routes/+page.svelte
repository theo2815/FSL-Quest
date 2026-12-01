<script lang="ts">
	import { t } from '#lib/data/text.svelte.ts';
	import Icon from '#lib/ui/Icon.svelte';
</script>

<svelte:head>
	<title>{t('brand')}</title>
</svelte:head>

<main>
	<Icon name="tree-palm" />
	<h1>{t('brand')}</h1>
	<p>{t('s02.lead')}</p>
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
