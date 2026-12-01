<script lang="ts">
	// A builder (the lesson builder, the exam builder): the list to pick from, and the tray of what is picked. The tray
	// is under the list on a phone and a column beside it from 37.5em of AppFrame.
	import type { Snippet } from 'svelte';

	type Props = {
		/** The tray's title, such as "Picked signs". */
		trayTitle: string;
		/** What is in the tray: the count line and the picked items. */
		tray: Snippet;
		/** The list to pick from. */
		children: Snippet;
	};
	let { trayTitle, tray, children }: Props = $props();
	const id = $props.id();
</script>

<div class="builder">
	<div class="list">{@render children()}</div>
	<section class="tray" aria-labelledby={id}>
		<h2 class="title" {id}>{trayTitle}</h2>
		{@render tray()}
	</section>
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
	@container app (min-width: 37.5em) {
		.builder {
			grid-template-columns: minmax(0, 1fr) minmax(0, 16rem);
			gap: var(--space-5);
			align-items: start;
		}
	}
</style>
