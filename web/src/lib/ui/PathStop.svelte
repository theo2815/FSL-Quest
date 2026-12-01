<script lang="ts" module>
	// The 5 marks of FR-24, each an icon and words (design-system.md § Components: marks).
	const MARKS = {
		locked: 'lock',
		'not-started': 'circle',
		'in-progress': 'circle-dot',
		completed: 'circle-check',
		mastered: 'star'
	} as const;
	export type StopStatus = keyof typeof MARKS;
	/** Every mark, for the gallery. */
	export const STOP_STATUSES = Object.keys(MARKS) as StopStatus[];
</script>

<script lang="ts">
	// A stop on the quest map (FR-24): a disc with its mark, the mark's words and the step's name. Your next stop has a
	// teal ring and says "Next". A locked stop stays a button, so it is found in order, and says what opens it.
	import Icon from './Icon.svelte';
	import StatusChip from './StatusChip.svelte';

	type Props = {
		status: StopStatus;
		/** The mark's words: "Locked", "In progress". */
		word: string;
		/** The step: "Lesson 1 · A to E". */
		name: string;
		/** On a locked stop: what opens it. */
		opens?: string;
		/** The words "Next": this is your next stop. */
		next?: string;
		/** "Needs internet once": the step is not on this phone yet. */
		needsInternet?: string;
		island?: 1 | 2 | 3 | 4;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onopen?: () => void;
	};
	let { status, word, name, opens, next, needsInternet, island = 1, look, onopen }: Props = $props();
	const locked = $derived(status === 'locked');
</script>

<button
	type="button"
	class="stop island-{island} {look ? `is-${look}` : ''}"
	data-status={status}
	aria-current={next ? 'step' : undefined}
	aria-disabled={locked ? 'true' : undefined}
	onclick={locked ? undefined : onopen}
>
	{#if next}<span class="here"><Icon name="arrow-right" />{next}</span>{/if}
	<span class="disc"><Icon name={MARKS[status]} /></span>
	<span class="word">{word}</span>
	<span class="name">{name}</span>
	{#if locked && opens}<span class="opens">{opens}</span>{/if}
	{#if needsInternet}<StatusChip status="needs-internet" text={needsInternet} />{/if}
</button>

<style>
	.stop {
		--island: var(--c-island-1);
		--edge: 0.3125rem;
		display: inline-grid;
		justify-items: center;
		align-content: start;
		gap: var(--space-1);
		box-sizing: border-box;
		min-inline-size: var(--tap-min);
		min-block-size: var(--tap-min);
		max-inline-size: 100%;
		padding: var(--space-2);
		border: 0;
		border-radius: var(--radius-md);
		background: none;
		color: var(--c-text);
		font: inherit;
		text-align: center;
		overflow-wrap: anywhere;
		hyphens: auto;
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
	.disc {
		display: grid;
		place-items: center;
		inline-size: 4rem;
		block-size: 4rem;
		border: 0.1875rem solid var(--c-text);
		border-radius: 50%;
		background: var(--island);
		color: var(--c-text);
		box-shadow: 0 var(--edge) 0 var(--c-text);
		translate: 0 calc(0.3125rem - var(--edge));
		transition:
			translate var(--dur-fast) var(--ease-out),
			box-shadow var(--dur-fast) var(--ease-out);
	}
	.disc :global(.icon svg) {
		inline-size: 2rem;
		block-size: 2rem;
	}
	.word {
		margin-block-start: var(--space-1);
		font-weight: var(--weight-strong);
	}
	.name {
		font-size: var(--text-sm);
		font-weight: var(--weight-strong);
	}
	.opens {
		max-inline-size: 10rem;
		color: var(--c-text-2);
		font-size: var(--text-sm);
	}
	.here {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		padding: 0 var(--space-2);
		border-radius: var(--radius-pill);
		background: var(--c-action);
		color: var(--c-on-action);
		font: 400 var(--text-md) / var(--leading-tight) var(--font-display);
	}
	.stop:is(:hover, .is-hover) {
		--edge: 0.4375rem;
	}
	.stop:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.stop:is(:active, .is-pressed) {
		--edge: 0.0625rem;
	}
	.stop[aria-current='step'] .disc {
		outline: 0.25rem solid var(--c-primary);
		outline-offset: 0.1875rem;
	}
	[data-status='not-started'] .disc {
		background: var(--c-surface);
	}
	[data-status='completed'] .disc {
		background: var(--c-right-fill);
	}
	[data-status='mastered'] .disc {
		border-color: var(--c-action-press);
		background: var(--c-action);
		color: var(--c-on-action);
		box-shadow: 0 var(--edge) 0 var(--c-action-press);
	}
	/* Locked: flat, dashed, locked colours; no lift or press. */
	.stop[aria-disabled='true'] {
		--edge: 0px;
		cursor: default;
	}
	[data-status='locked'] .disc {
		border-style: dashed;
		border-color: var(--c-locked-edge);
		background: var(--c-locked);
		color: var(--c-on-locked);
		box-shadow: none;
		translate: 0;
	}
</style>
