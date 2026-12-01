<script lang="ts">
	// The buttons at the end of a screen or a card: stacked full width on a phone, side by side when there is room.
	// The first button is the main way forward, so it is first in reading and tab order.
	import type { Snippet } from 'svelte';

	let { children }: { children: Snippet } = $props();
</script>

<div class="actions">{@render children()}</div>

<style>
	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-3);
	}
	/* Each button takes a share of the row and wraps to its own full-width line when the row is under about 2 x 14rem. */
	/* On a laptop a button stops at 24rem: a full-width button there reads as a banner, not a button. */
	.actions > :global(*) {
		flex: 1 1 14rem;
		max-inline-size: 24rem;
	}
</style>
