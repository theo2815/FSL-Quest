<script lang="ts" module>
	// Each result's mark: an icon beside the words, so it reads in grey (NFR-26). A miss is warm, never alarm red (FR-52).
	const MARKS = { right: 'circle-check', miss: 'x', answer: 'check' } as const;
	export type OptionState = 'rest' | keyof typeof MARKS | 'off';
</script>

<script lang="ts">
	// A quiz option of Watch & Pick and Match (design-system.md § Part B; FR-28, FR-29). After the answer every option
	// is off; the right one, the miss and the right answer keep their marks, and the answer shows at once after a miss.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	type Props = {
		/** The option's words. Leave out when `children` holds a small SignerBox (a Match sign). */
		label?: string;
		/** A letter in front: A, B, C, D. */
		letter?: string;
		state?: OptionState;
		/** The words of the mark: "Right", "Not this one", "The answer"; "Chosen" with `chosen`, "Not a pair" in Match. */
		mark?: string;
		/** Match: the first tap of a pair, waiting for the second (stays down, shows a check). */
		chosen?: boolean;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		children?: Snippet;
		onpick?: () => void;
	};
	let { label, letter, state = 'rest', mark, chosen, look, children, onpick }: Props = $props();
	// One or two characters are the answer itself (a letter such as A, Ñ or NG, or a number): centred and big (audit L569).
	const solo = $derived(!children && !letter && [...(label ?? '')].length > 0 && [...(label ?? '')].length <= 2);
	const icon = $derived(state === 'rest' || state === 'off' ? (chosen ? 'check' : undefined) : MARKS[state]);
</script>

<button
	type="button"
	class="option {look ? `is-${look}` : ''}"
	class:solo
	disabled={state !== 'rest'}
	aria-pressed={chosen}
	data-status={state === 'rest' || state === 'off' ? undefined : state}
	onclick={onpick}
>
	{#if letter}<span class="letter">{letter}</span>{/if}
	{#if children}{@render children()}{:else}<span class="words">{label}</span>{/if}
	<!-- The status line is always there, empty until a mark comes, so a row never grows after an answer. -->
	<span class="mark">{#if mark}{#if icon}<Icon name={icon} />{/if}{mark}{/if}</span>
</button>

<style>
	.option {
		--edge: var(--press-depth);
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		align-content: center;
		gap: var(--space-1) var(--space-3);
		box-sizing: border-box;
		inline-size: 100%;
		min-block-size: var(--tap-min);
		margin-block-end: var(--press-depth);
		padding: var(--space-3) var(--space-4);
		border: 0.1875rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		box-shadow: 0 var(--edge) 0 var(--c-locked-edge);
		translate: 0 calc(var(--press-depth) - var(--edge));
		font: var(--weight-strong) var(--text-lg) / var(--leading-tight) var(--font-body);
		text-align: start;
		overflow-wrap: anywhere;
		hyphens: auto;
		cursor: pointer;
		transition:
			translate var(--dur-fast) var(--ease-out),
			box-shadow var(--dur-fast) var(--ease-out),
			background-color var(--dur-fade),
			border-color var(--dur-fade);
	}
	.words {
		flex: 1 1 8rem;
		min-inline-size: 0;
	}
	.solo {
		text-align: center;
	}
	.solo .words {
		font: 400 var(--text-2xl) / 1 var(--font-display);
	}
	.letter {
		display: grid;
		place-items: center;
		flex: none;
		inline-size: 2rem;
		block-size: 2rem;
		border-radius: var(--radius-sm);
		background: var(--c-bg-2);
		font: 400 var(--text-lg) / 1 var(--font-display);
	}
	/* Its own line under the words. The icon sits in the text, so a long mark wraps between words, not inside one. */
	.mark {
		flex-basis: 100%;
		min-block-size: 1.25em;
		font-size: var(--text-md);
		text-align: end;
	}
	.solo .mark {
		text-align: center;
	}
	.mark :global(.icon) {
		margin-inline-end: var(--space-1);
		vertical-align: middle;
	}
	.mark :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.option:is(:hover, .is-hover) {
		--edge: calc(var(--press-depth) + 0.125rem);
		border-color: var(--c-text-2);
	}
	.option:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.option:is(:active, .is-pressed) {
		--edge: var(--press-depth-down);
	}
	/* Chosen: picked and waiting (Match: the first of a pair). */
	.option[aria-pressed='true'] {
		--edge: var(--press-depth-down);
		border-color: var(--c-primary);
		background: var(--c-bg-2);
	}
	/* The tile keeps its own colour, so a chosen row still shows its letter tile. */
	.option[aria-pressed='true'] .letter {
		background: var(--c-surface);
	}
	.option:disabled {
		--edge: 0px;
		translate: 0;
		cursor: default;
	}
	.option:disabled:not([data-status]) {
		border-style: dashed;
		background: var(--c-locked);
		color: var(--c-on-locked);
	}
	.option[data-status='right'] {
		border-color: var(--c-right);
		background: var(--c-right-fill);
	}
	/* A miss has a dashed edge and right a solid one: in grey their fills match, so the edge tells them apart (NFR-26). */
	.option[data-status='miss'] {
		border-style: dashed;
		border-color: var(--c-miss);
		background: var(--c-miss-fill);
	}
	.option[data-status='answer'] {
		border-color: var(--c-right);
	}
	.option[data-status='answer'] .mark {
		color: var(--c-right);
	}
</style>
