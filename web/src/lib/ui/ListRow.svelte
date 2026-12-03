<script lang="ts">
	// One row of a list: class work, a way to practise, an exam item. An icon disc, a title, a line, a status. With
	// `onopen` the whole row is one control; `off` is dashed and its status says why; buttons go in as children.
	import type { ComponentProps, Snippet } from 'svelte';
	import Button from './Button.svelte';
	import Icon from './Icon.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import type { Mark } from './mark.ts';

	type Props = {
		title: string;
		/** The icon in the disc at the start. Leave it out for a plain row, such as an exam item. */
		icon?: string;
		/** The line under the title. */
		text?: string;
		/** Small lines, such as "Class lesson · due Dec 5" or what a button does. */
		notes?: string[];
		/** The row's state, an icon and words (NFR-26). On an `off` row it says why the row is off. */
		status?: Mark;
		/** The row cannot be opened now, such as class work that needs internet once. */
		off?: boolean;
		/** A teacher's row: a calm sand disc, never an island colour. */
		calm?: boolean;
		/** A row inside a card: a line above it instead of a box of its own, so no box sits in a box (AF-39). */
		flat?: boolean;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onopen?: () => void;
		/** A small picture inside the row, under its lines and inside its tap area, such as a lesson's stars (AF-32). */
		below?: Snippet;
		/** Buttons under the row, such as "Report a camera miss". */
		children?: Snippet;
		/** Row buttons, quiet unless a kind is given, each with an optional short line under it saying what it does
		 * (such as "Leaves this item out of the score."). They come after the children. */
		actions?: (ComponentProps<typeof Button> & { note?: string })[];
	};
	let { title, icon, text, notes = [], status, off = false, calm = false, flat = false, look, onopen, below, children, actions = [] }: Props = $props();
</script>

{#snippet inside()}
	{#if icon}<span class="disc" class:calm><Icon name={icon} /></span>{/if}
	<span class="body">
		<span class="title">{title}</span>
		{#if text}<span>{text}</span>{/if}
		{#each notes as note (note)}<span class="note">{note}</span>{/each}
		{#if status}<InlineStatus inline {...status} />{/if}
		{@render below?.()}
	</span>
{/snippet}

{#if onopen && !off}
	<button type="button" class="row open {look ? `is-${look}` : ''}" onclick={onopen}>{@render inside()}</button>
{:else}
	<div class="row" class:flat aria-disabled={off ? 'true' : undefined}>
		{@render inside()}
		{#if children || actions.length}
			<span class="actions">
				{@render children?.()}
				{#each actions as { note, ...button }, a (a)}
					<span class="act"><Button kind="quiet" {...button} />{#if note}<span class="note">{note}</span>{/if}</span>
				{/each}
			</span>
		{/if}
	</div>
{/if}

<style>
	/* The disc stays beside the words at every width; buttons go under both. */
	.row {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		align-items: start;
		gap: var(--space-3);
		box-sizing: border-box;
		inline-size: 100%;
		min-block-size: var(--tap-min);
		min-inline-size: 0;
		margin: 0;
		padding: var(--space-3) var(--space-4);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--text-md) / var(--leading-body) var(--font-body);
		text-align: start;
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.open {
		box-shadow: 0 0.25rem 0 var(--c-locked-edge);
		cursor: pointer;
		transition:
			translate var(--dur-fast) var(--ease-out),
			box-shadow var(--dur-fast) var(--ease-out),
			border-color var(--dur-fade);
	}
	.open:is(:hover, .is-hover) {
		border-color: var(--c-text-2);
	}
	.open:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.open:is(:active, .is-pressed) {
		box-shadow: 0 0.0625rem 0 var(--c-locked-edge);
		translate: 0 0.1875rem;
	}
	.row:has(.disc) {
		grid-template-columns: auto minmax(0, 1fr);
	}
	.flat {
		border-width: 0.125rem 0 0;
		border-radius: 0;
		padding-inline: 0;
		background: none;
	}
	.row[aria-disabled='true'] {
		border-style: dashed;
	}
	.disc {
		display: grid;
		place-items: center;
		inline-size: 3rem;
		block-size: 3rem;
		border-radius: 50%;
		background: var(--c-island-1);
	}
	.calm {
		background: var(--c-bg-2);
	}
	.body {
		display: grid;
		gap: var(--space-1);
		min-inline-size: 0;
	}
	.title {
		font: 400 var(--text-lg) / var(--leading-tight) var(--font-display);
	}
	.note {
		font-size: var(--text-sm);
		font-weight: var(--weight-strong);
		color: var(--c-text-2);
	}
	/* Each button starts as wide as its words and they share a line when there is room ("Allow a redo" never breaks
	 * because a neighbour took an equal share); alone on a line a button takes the full width. */
	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
		grid-column: 1 / -1;
	}
	.actions :global(.btn) {
		flex: 1 1 auto;
	}
	/* A button with its line under it: the pair takes the button's place in the row, as wide as the button. */
	.act {
		display: grid;
		flex: 1 1 auto;
		gap: var(--space-1);
		align-content: start;
	}
	.act .note {
		contain: inline-size; /* the line wraps under its button and never widens it */
	}
</style>
