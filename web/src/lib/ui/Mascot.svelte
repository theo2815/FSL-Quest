<script lang="ts">
	// The character's slot: a pose and a short line beside the words (design-system.md § Components).
	// Until the character's own tasks wire the art (CH-11B), the pose is a labelled box. The words around it always
	// carry the instruction, so the whole slot is hidden from screen readers and every screen works with it hidden
	// (NFR-23; the gallery's character switch hides every [data-mascot] at once).
	type Props = {
		/** The pose's name, such as rest, look, hooray. */
		pose: string;
		/** A line of 12 words or fewer, in a speech bubble. */
		line?: string;
		small?: boolean;
	};
	let { pose, line, small = false }: Props = $props();
</script>

<div class="mascot" class:small data-mascot={pose} aria-hidden="true">
	<div class="slot">{pose}</div>
	{#if line}<p class="bubble">{line}</p>{/if}
</div>

<style>
	.mascot {
		display: flex;
		flex-wrap: wrap;
		align-items: flex-end;
		gap: var(--space-2);
		min-inline-size: 0;
	}
	/* Stand-in for the art: the pose's name in a dashed box. */
	.slot {
		display: grid;
		place-items: center;
		flex: none;
		box-sizing: border-box;
		inline-size: 6rem;
		block-size: 6rem;
		padding: var(--space-1);
		border: 0.125rem dashed var(--c-text-2);
		border-radius: var(--radius-md);
		color: var(--c-text-2);
		font-size: var(--text-sm);
		text-align: center;
		overflow-wrap: anywhere;
	}
	.small .slot {
		inline-size: 4rem;
		block-size: 4rem;
	}
	.bubble {
		flex: 1 1 8rem;
		min-inline-size: 0;
		max-inline-size: 16rem;
		margin: 0;
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-text);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
</style>
