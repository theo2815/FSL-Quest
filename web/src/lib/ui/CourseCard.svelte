<script lang="ts">
	// A course card (design-system.md § Components): one island per card and the whole card is one control. A locked
	// card is dashed, shows a lock and says what opens it (FR-22, FR-23); "You are here" is a thick teal border and words.
	// The same card stands for a class the user joined (the sun colour) and one the user teaches (calm sand).
	import Icon from './Icon.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import type { Mark } from './mark.ts';
	import Loading from './Loading.svelte';

	type Props = {
		title: string;
		/** The line under the title. On a locked card: what opens it. */
		text: string;
		/** The marks under the line: an icon and words each (NFR-26). */
		marks?: Mark[];
		/** How much of the course is done, 0 to 100 (FR-65): a bar under `text`, which says it in words. */
		progress?: number;
		/** The picture's icon; a locked card always shows the lock. */
		icon?: string;
		/** A course island 1 to 4, a class the user joined, or a class the user teaches. */
		island?: 1 | 2 | 3 | 4 | 'class' | 'teach';
		/** "You are here": the course the user is in. */
		current?: boolean;
		locked?: boolean;
		/** The words while the card loads, beside a turning circle; grey blocks stand in for the title and line. */
		loading?: string;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onopen?: () => void;
	};
	let { title, text, progress, marks = [], icon = 'tree-palm', island = 1, current = false, locked = false, loading, look, onopen }: Props =
		$props();
</script>

{#snippet body()}
	<span class="art"><Icon name={locked ? 'lock' : icon} /></span>
	<span class="body">
		<span class="title">{title}</span>
		<span class="text">{text}</span>
		{#if progress !== undefined}<progress max="100" value={progress} aria-hidden="true"></progress>{/if}
		{#each marks as mark (mark.text)}
			<span class="meta"><InlineStatus inline {...mark} /></span>
		{/each}
	</span>
{/snippet}

{#if loading}
	<div class="card loading" aria-busy="true">
		<span class="art"></span>
		<div class="body"><Loading text={loading} blocks={2} /></div>
	</div>
{:else if locked}
	<div class="card island-{island}" aria-disabled="true">{@render body()}</div>
{:else}
	<button
		type="button"
		class="card island-{island} {look ? `is-${look}` : ''}"
		aria-current={current ? 'true' : undefined}
		onclick={onopen}>{@render body()}</button
	>
{/if}

<style>
	.card {
		--island: var(--c-island-1);
		--edge: var(--press-depth);
		display: flex;
		flex-direction: column;
		box-sizing: border-box;
		inline-size: 100%;
		min-block-size: var(--tap-min);
		margin: 0 0 var(--press-depth);
		padding: 0;
		overflow: hidden;
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--text-md) / var(--leading-body) var(--font-body);
		text-align: start;
		box-shadow: 0 var(--edge) 0 var(--c-locked-edge);
		translate: 0 calc(var(--press-depth) - var(--edge)); /* the card sinks as its edge shrinks, like a button */
		transition:
			translate var(--dur-fast) var(--ease-out),
			box-shadow var(--dur-fast) var(--ease-out),
			border-color var(--dur-fade);
	}
	button.card {
		cursor: pointer;
	}
	.island-2 {
		--island: var(--c-island-2);
	}
	.island-3 {
		--island: var(--c-island-3);
	}
	.island-4 {
		--island: var(--c-island-4);
	}
	/* A class card is the sun colour, so it never looks like a course island; a class the user teaches is calm sand. */
	.island-class {
		--island: var(--c-island-5);
	}
	.island-teach {
		--island: var(--c-bg-2);
	}
	.art {
		display: grid;
		place-items: center;
		min-block-size: 6rem;
		background: var(--island);
		color: var(--c-text);
	}
	.art :global(.icon svg) {
		inline-size: 3rem;
		block-size: 3rem;
	}
	.body {
		display: grid;
		gap: var(--space-2);
		padding: var(--space-4);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.title {
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
	}
	.text {
		color: var(--c-text-2);
	}
	/* The browser's own bar, only tinted, as in ProgressBar; the words above already say it. */
	progress {
		inline-size: 100%;
		accent-color: var(--c-primary);
	}
	.meta :global(.status) {
		color: var(--c-text);
	}
	.meta :global(.status.right) {
		color: var(--c-right);
	}
	.meta :global(.status.miss) {
		color: var(--c-miss);
	}
	.card:is(:hover, .is-hover) {
		--edge: calc(var(--press-depth) + 0.125rem);
		border-color: var(--c-text-2);
	}
	.card:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.card:is(:active, .is-pressed) {
		--edge: var(--press-depth-down);
	}
	/* You are here: a thick teal border, and the words say it too. */
	.card[aria-current='true'] {
		border: 0.1875rem solid var(--c-primary);
	}
	.card[aria-current='true'] .meta :global(.status) {
		color: var(--c-link);
	}
	/* Locked: flat, dashed, locked colours; the words say what opens it. */
	.card[aria-disabled='true'] {
		--edge: 0px;
		translate: 0;
		border-style: dashed;
		background: var(--c-locked);
		color: var(--c-on-locked);
		cursor: not-allowed;
	}
	.card[aria-disabled='true'] :is(.art, .text, .meta :global(.status)) {
		background: var(--c-locked);
		color: var(--c-on-locked);
	}
	.loading {
		cursor: progress;
	}
	.loading .art {
		background: var(--c-bg-2);
	}
</style>
