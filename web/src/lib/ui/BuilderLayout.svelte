<script lang="ts">
	// A builder (the lesson builder, the exam builder): the list to pick from, and the tray of what is picked. The tray
	// is under the list on a phone and a column beside it from 37.5em of AppFrame. The bar (the count and the main
	// button) sticks to the bottom of a phone screen while the list scrolls, and sits under the tray beside it.
	import type { Snippet } from 'svelte';

	type Props = {
		/** The tray's title, such as "Picked signs". */
		trayTitle: string;
		/** What is in the tray: the picked items. */
		tray: Snippet;
		/** The sticky bar: the count ("2 of 8 picked") and the main button, with any line about them. */
		bar?: Snippet;
		/** The list to pick from. */
		children: Snippet;
	};
	let { trayTitle, tray, bar, children }: Props = $props();
	const id = $props.id();
</script>

<div class="builder">
	<div class="list">{@render children()}</div>
	<section class="tray" aria-labelledby={id}>
		<h2 class="title" {id}>{trayTitle}</h2>
		{@render tray()}
	</section>
	<!-- A child of the builder, not of the tray, so on a phone it can stay in view over the whole list. -->
	{#if bar}<div class="bar">{@render bar()}</div>{/if}
</div>

<style>
	.builder,
	.list,
	.tray {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		align-content: start;
		min-inline-size: 0;
	}
	.tray {
		gap: var(--space-3);
		padding: var(--space-4);
		border: 0.1875rem solid var(--c-primary);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
	}
	.title {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
	/* The same sticky bar as ActionRow's, so it never hides the last line. The count and the button share a line
	   while there is room; a longer line about them takes its own. */
	.bar {
		position: sticky;
		inset-block-end: 0;
		z-index: 1;
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2) var(--space-3);
		padding-block: var(--space-3) calc(var(--space-3) + env(safe-area-inset-bottom, 0px));
		border-block-start: 0.125rem solid var(--c-locked-edge);
		background: var(--c-bg);
	}
	.bar > :global(*) {
		flex: 1 1 auto;
	}
	/* As ActionRow's sticky bar: a focused row scrolls into view above the bar, and a short screen keeps it in place. */
	:global(html):has(.bar) {
		scroll-padding-block-end: 10rem;
	}
	@media (height < 30em) {
		.bar {
			position: static;
		}
	}
	@container app (min-width: 37.5em) {
		.builder {
			grid-template-columns: minmax(0, 1fr) minmax(0, 16rem);
			grid-template-rows: auto 1fr;
			gap: var(--space-5);
			align-items: start;
		}
		.list {
			grid-row: 1 / span 2;
		}
		/* Beside the list the bar is part of the column under the tray, in its own place. */
		.bar {
			grid-column: 2;
			position: static;
			padding: 0;
			border: 0;
			background: none;
		}
	}
</style>
