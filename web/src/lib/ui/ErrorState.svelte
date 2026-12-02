<script lang="ts">
	// Something went wrong: what happened and what to do, in plain words, with a way forward and no code (NFR-33).
	// Warm, never alarm red.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	type Props = {
		title: string;
		text: string;
		icon?: string;
		/** One or two Buttons: the way forward. Left out only where the page itself gives one (a Skip, a sheet's buttons). */
		children?: Snippet;
	};
	let { title, text, icon = 'triangle-exclamation-point', children }: Props = $props();
</script>

<div class="error" data-status="error">
	<Icon name={icon} />
	<div class="body">
		<p class="title">{title}</p>
		<p>{text}</p>
		{#if children}<div class="actions">{@render children()}</div>{/if}
	</div>
</div>

<style>
	.error {
		display: flex;
		flex-wrap: wrap;
		align-items: flex-start;
		gap: var(--space-2) var(--space-3);
		padding: var(--space-4);
		border: 0.1875rem solid var(--c-miss);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.error > :global(.icon) {
		color: var(--c-miss);
	}
	.error > :global(.icon svg) {
		inline-size: 2rem;
		block-size: 2rem;
	}
	/* Drops under the icon when narrow. */
	.body {
		flex: 1 1 12rem;
		display: grid;
		gap: var(--space-2);
		min-inline-size: 0;
	}
	p {
		margin: 0;
	}
	.title {
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
	}
</style>
