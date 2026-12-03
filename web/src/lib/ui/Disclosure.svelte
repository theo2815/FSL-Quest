<script lang="ts">
	// A part of a page that folds away, such as the students with nothing to follow up on the class progress (SCR-87).
	// Closed, only its line shows, with a chevron that turns when it opens. The browser's own details and summary, so a
	// tap, Enter or Space opens it with no script, and a screen reader says whether it is open. Its content is on the page
	// only while open, so nothing folded away is read or checked as if it showed.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	type Props = { label: string; icon?: string; open?: boolean; children: Snippet };
	let { label, icon, open = $bindable(false), children }: Props = $props();
</script>

<details class="fold" bind:open>
	<summary>
		{#if icon}<Icon name={icon} />{/if}
		<span class="label">{label}</span>
		<span class="chev"><Icon name="chevron-right" /></span>
	</summary>
	{#if open}<div class="body">{@render children()}</div>{/if}
</details>

<style>
	.fold {
		display: grid;
		gap: var(--space-3);
		min-inline-size: 0;
	}
	summary {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		min-block-size: var(--tap-min);
		padding: var(--space-2) var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-link);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		list-style: none;
		cursor: pointer;
	}
	summary::-webkit-details-marker {
		display: none;
	}
	summary:hover {
		background: var(--c-bg-2);
	}
	summary:focus-visible {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.label {
		flex: 1;
	}
	.chev {
		display: inline-flex;
	}
	.fold[open] .chev {
		rotate: 90deg;
	}
	.body {
		display: grid;
		gap: var(--space-3);
		min-inline-size: 0;
	}
</style>
