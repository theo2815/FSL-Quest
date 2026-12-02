<script lang="ts">
	// Nothing here yet: why, what to do, and one way forward. The character may stand beside it; the words never
	// depend on it (NFR-23).
	import type { Snippet } from 'svelte';
	import Instruction from './Instruction.svelte';
	import Mascot, { type Body, type Use } from './Mascot.svelte';

	type Props = {
		title: string;
		/** What to do: an icon and a line of 12 words or fewer. */
		icon: string;
		text: string;
		mascot?: { pose?: Body; use?: Use; line?: string };
		/** The one way forward: a Button. */
		children?: Snippet;
	};
	let { title, icon, text, mascot, children }: Props = $props();
</script>

<div class="empty">
	{#if mascot}<Mascot {...mascot} />{/if}
	<p class="title">{title}</p>
	<Instruction {icon} {text} />
	{@render children?.()}
</div>

<style>
	.empty {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		justify-items: center;
		gap: var(--space-3);
		padding: var(--space-6) var(--space-4);
		border: 0.125rem dashed var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		text-align: center;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	/* The character and the instruction line up with the centred words. */
	.empty :global(:is([data-mascot], [data-instruction])) {
		justify-content: center;
	}
	.title {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
</style>
