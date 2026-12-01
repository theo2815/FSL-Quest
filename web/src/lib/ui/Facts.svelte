<script lang="ts">
	// A short list of facts, each an icon and a line, with an optional bold head (a label above its value).
	import Icon from './Icon.svelte';

	type Fact = { icon: string; text: string; head?: string };
	/** big: larger words, for a result (points, stars). */
	let { items, big = false }: { items: Fact[]; big?: boolean } = $props();
</script>

<ul class="facts" class:big>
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
</style>
