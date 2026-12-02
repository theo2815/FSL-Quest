<script lang="ts">
	// A section card with an icon title and an optional hint, such as a group of Settings.
	// A group of choices (radio buttons, tick boxes) is a fieldset, so its title names the choices.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	type Props = { title: string; icon: string; hint?: string; fieldset?: boolean; children?: Snippet };
	let { title, icon, hint, fieldset = false, children }: Props = $props();
	const id = $props.id();
</script>

{#snippet inside()}
	{@render children?.()}
	{#if hint}<p class="hint">{hint}</p>{/if}
{/snippet}

{#if fieldset}
	<fieldset class="group">
		<legend class="title"><Icon name={icon} /><span>{title}</span></legend>
		{@render inside()}
	</fieldset>
{:else}
	<section class="group" aria-labelledby={id}>
		<h3 class="title" {id}><Icon name={icon} /><span>{title}</span></h3>
		{@render inside()}
	</section>
{/if}

<style>
	.group {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-3);
		min-inline-size: 0;
		margin: 0;
		padding: var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.title {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		margin: 0;
		padding: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
	/* Keeps the legend inside the box, so the grid gap applies. */
	legend.title {
		float: left;
		inline-size: 100%;
	}
	/* "The signs are always FSL" is a product promise, not a muted state: ink, not grey. */
	.group :global([data-status='fsl']) {
		color: var(--c-text);
	}
	.hint {
		margin: 0;
		color: var(--c-text-2);
	}
</style>
