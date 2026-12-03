<script lang="ts">
	// A state said in a line: an icon and short words, so it reads without colour (NFR-26).
	import Icon from './Icon.svelte';
	import type { Mark } from './mark.ts';

	/** `inline`: a span, for inside a button, a card or a table cell, where a paragraph may not go. */
	let { icon, text, tone = 'plain', status, quiet = false, inline = false }: Mark & { inline?: boolean } = $props();
</script>

<svelte:element this={inline ? 'span' : 'p'} class="status {tone}" class:quiet data-status={status ?? tone}
	><Icon name={icon} /><span>{text}</span></svelte:element
>

<style>
	.status {
		display: flex;
		align-items: flex-start;
		gap: var(--space-2);
		margin: 0;
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.status :global(.icon) {
		margin-block-start: 0.1em;
	}
	.status :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.right {
		color: var(--c-right);
	}
	.miss {
		color: var(--c-miss);
	}
	.offline {
		color: var(--c-offline);
	}
	.quiet {
		font-weight: var(--weight-body);
	}
</style>
