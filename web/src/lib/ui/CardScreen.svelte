<script lang="ts">
	// The Card layout (welcome, privacy, a result, a start screen): one centred card; the character above it on a phone
	// and a tablet, beside it from 64em of AppFrame. A long card makes the page longer, never cuts its words.
	import type { Snippet } from 'svelte';

	type Props = {
		/** The character (a Mascot). The card's words never depend on it (NFR-23). */
		mascot?: Snippet;
		children: Snippet;
	};
	let { mascot, children }: Props = $props();
</script>

<div class="cardscreen" class:has-mascot={mascot}>
	{#if mascot}<div class="mascot">{@render mascot()}</div>{/if}
	<div class="card">{@render children()}</div>
</div>

<style>
	.cardscreen {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		justify-items: center;
		align-content: center;
		gap: var(--space-4);
		min-block-size: 100%;
	}
	.mascot {
		display: flex;
		justify-content: center;
		min-inline-size: 0;
		max-inline-size: 100%;
	}
	.card {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		box-sizing: border-box;
		inline-size: min(100%, 34rem);
		padding: var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		--bar-bg: var(--c-surface); /* a sticky ActionRow in the card takes the card's fill, not the page's (AF-25) */
		box-shadow: var(--shadow-card);
	}
	@container app (min-width: 37.5em) {
		.card {
			padding: var(--space-5);
		}
	}
	@container app (min-width: 64em) {
		/* Bao stands at the card's top edge in a narrow column, his line under him, so the two read as one group (AF-7). */
		.cardscreen.has-mascot {
			grid-template-columns: minmax(0, 12rem) minmax(0, 34rem);
			justify-content: center;
			align-items: start;
			gap: var(--space-5);
		}
	}
</style>
