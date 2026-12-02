<script lang="ts">
	// The Focus layout of a lesson, a quiz, a camera step or an exam item: no tabs, one column on a phone and a tablet;
	// from 64em of AppFrame the media on the left and the words on the right (screens-public "Focus").
	import type { Snippet } from 'svelte';

	type Props = {
		/** Above both columns: the count line ("Sign 2 of 5"), a note. */
		head?: Snippet;
		/** The signer video, the camera, the character. */
		media?: Snippet;
		/** The words and the buttons. */
		children: Snippet;
		/** Uses the laptop's width even without media (a summary, an exam review). */
		wide?: boolean;
	};
	let { head, media, children, wide = false }: Props = $props();
</script>

<div class="focus" class:two={media} class:wide>
	{#if head}<div class="head">{@render head()}</div>{/if}
	{#if media}<div class="col">{@render media()}</div>{/if}
	<div class="col">{@render children()}</div>
</div>

<style>
	.focus,
	.head,
	.col {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		align-content: start;
		min-inline-size: 0;
	}
	.focus {
		inline-size: 100%;
		max-inline-size: 40rem;
		margin-inline: auto;
	}
	/* One column on a phone and a tablet either way, so the columns lend their boxes to the page (the same gap): a
	   sticky bar inside one then stays in view over the whole screen, not only over its own column (AF-6). */
	@container app (max-width: 63.99em) {
		.col {
			display: contents;
		}
	}
	@container app (min-width: 64em) {
		.focus:is(.two, .wide) {
			max-inline-size: 64rem;
		}
		.focus.two {
			grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
			gap: var(--space-4) var(--space-6);
		}
		.head {
			grid-column: 1 / -1;
		}
	}
</style>
