<script lang="ts">
	// Something is on its way: a turning circle with words (still under reduced motion), or grey blocks where the
	// content will be, with the same words. The words are never left out: a wait reads without the motion.
	import Icon from './Icon.svelte';

	let { text, blocks = 0 }: { text: string; /** How many grey lines stand in for the content. */ blocks?: number } = $props();
</script>

<div class="loading" aria-busy="true">
	{#each { length: blocks }, i}
		<span class="block" style:inline-size="{90 - (i % 3) * 20}%"></span>
	{/each}
	<p role="status" data-status="loading"><span class="spin"><Icon name="circle-dashed" /></span><span>{text}</span></p>
</div>

<style>
	.loading {
		display: grid;
		gap: var(--space-2);
		min-inline-size: 0;
	}
	.block {
		display: block;
		block-size: 1em;
		border-radius: var(--radius-sm);
		background: var(--c-bg-2);
	}
	p {
		display: flex;
		align-items: flex-start;
		gap: var(--space-2);
		margin: 0;
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	p :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.spin {
		display: inline-flex;
		margin-block-start: 0.1em;
	}
	@media (prefers-reduced-motion: no-preference) {
		.spin {
			animation: spin 1.2s linear infinite;
		}
	}
	@keyframes spin {
		to {
			rotate: 1turn;
		}
	}
</style>
