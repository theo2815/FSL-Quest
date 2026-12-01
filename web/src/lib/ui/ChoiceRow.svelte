<script lang="ts">
	// One choice in a list: one of many (a radio button) or many of many (a tick box). The whole row is its label, so
	// it is 48 px tall or more (NFR-27). A group of choices goes in a `Group` with `fieldset`, whose title names them.
	import InlineStatus from './InlineStatus.svelte';
	import type { Mark } from './mark.ts';

	type Props = {
		label: string;
		/** one: a radio button of the group `name`; many: a tick box. */
		type?: 'one' | 'many';
		/** The group's name; the radio buttons of one group share it. */
		name?: string;
		chosen?: boolean;
		/** A second line, an icon and words, such as "Locked on your map. You can still pick it." */
		sub?: Mark;
		/** It cannot be picked; `sub` says why, such as "Already assigned, due Dec 6". */
		off?: boolean;
		/** Gallery only: show the focus look standing still. */
		look?: 'focus';
		onchange?: (chosen: boolean) => void;
	};
	let { label, type = 'one', name, chosen = $bindable(false), sub, off = false, look, onchange }: Props = $props();

	function change(event: Event) {
		chosen = (event.currentTarget as HTMLInputElement).checked;
		onchange?.(chosen);
	}
</script>

<label class="choice {look ? `is-${look}` : ''}">
	<input type={type === 'one' ? 'radio' : 'checkbox'} {name} checked={chosen} disabled={off} onchange={change} />
	{#if sub}
		<span class="body"><span>{label}</span><InlineStatus inline {...sub} /></span>
	{:else}
		<span>{label}</span>
	{/if}
</label>

<style>
	.choice {
		display: flex;
		align-items: center;
		gap: var(--space-3);
		box-sizing: border-box;
		min-block-size: var(--tap-min);
		min-inline-size: 0;
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
		cursor: pointer;
	}
	input {
		flex: none;
		inline-size: 1.5rem;
		block-size: 1.5rem;
		margin: 0;
		accent-color: var(--c-primary);
		cursor: inherit;
	}
	.choice:has(input:focus-visible),
	.is-focus {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	/* Chosen: a thick teal border and a sand fill beside the native mark, so it reads in grey too. */
	.choice:has(input:checked) {
		border: 0.1875rem solid var(--c-primary);
		background: var(--c-bg-2);
	}
	.choice:has(input:disabled) {
		border-style: dashed;
		background: var(--c-locked);
		color: var(--c-on-locked);
		cursor: not-allowed;
	}
	.body {
		display: grid;
		gap: var(--space-1);
		min-inline-size: 0;
	}
	.body :global(.status) {
		font-size: var(--text-sm);
	}
</style>
