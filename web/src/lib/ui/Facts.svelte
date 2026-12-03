<script lang="ts">
	// A short list of facts, each an icon and a line, with an optional bold head (a label above its value).
	import Icon from './Icon.svelte';

	type Fact = { icon: string; text: string; head?: string };
	/** big: larger words, for a result (points, stars). tiles: a row of tiles with a large head, for a summary such as
	 * Progress' stars, points and badges (AF-32); the row stacks when the words grow. */
	let { items, big = false, tiles = false }: { items: Fact[]; big?: boolean; tiles?: boolean } = $props();
</script>

<ul class="facts" class:big class:tiles>
	{#each items as fact, i (i)}
		<li>
			<Icon name={fact.icon} />
			{#if fact.head}
				<span class="pair"><b>{fact.head}</b><span>{fact.text}</span></span>
			{:else}
				<span>{fact.text}</span>
			{/if}
		</li>
	{/each}
</ul>

<style>
	.facts {
		display: grid;
		gap: var(--space-3);
		margin: 0;
		padding: 0;
		list-style: none;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.big {
		font-size: var(--text-lg);
		font-weight: var(--weight-strong);
	}
	li {
		display: flex;
		gap: var(--space-2);
		align-items: flex-start;
		min-inline-size: 0;
	}
	li :global(.icon) {
		margin-block-start: 0.1em;
		color: var(--c-primary);
	}
	li :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.pair {
		display: grid;
		min-inline-size: 0;
	}
	/* One tile a row on a phone, three across from about 560 px (11em each, so 200% text stacks them again). A tile
	   three across a phone is too narrow for "pinakamahusay" without a break inside the word. */
	.tiles {
		grid-template-columns: repeat(auto-fit, minmax(min(100%, 11em), 1fr));
	}
	.tiles li {
		align-items: center;
		gap: var(--space-3);
		padding: var(--space-3) var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		box-shadow: var(--shadow-card);
	}
	.tiles li :global(.icon svg) {
		inline-size: 2rem;
		block-size: 2rem;
	}
	/* The head (the number and its word) is large and breaks only between words. */
	.tiles b {
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
		overflow-wrap: normal;
	}
</style>
