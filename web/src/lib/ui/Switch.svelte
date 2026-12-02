<script lang="ts">
	// An on and off setting: a native tick box with role="switch". The state is also said in words beside it, so it
	// reads in grey and to a screen reader (NFR-26). Off with its reason: the words say why it cannot change.
	import InlineStatus from './InlineStatus.svelte';

	type Props = {
		label: string;
		/** A line under the label. */
		text?: string;
		on?: boolean;
		/** The words for each state, such as "On" and "Off". */
		onWord: string;
		offWord: string;
		/** It cannot change now, and why, such as "Needs an account". */
		off?: string;
		/** Gallery only: show the focus look standing still. */
		look?: 'focus';
		onchange?: (on: boolean) => void;
	};
	let { label, text, on = $bindable(false), onWord, offWord, off, look, onchange }: Props = $props();

	function change(event: Event) {
		on = (event.currentTarget as HTMLInputElement).checked;
		onchange?.(on);
	}
</script>

<label class="row {look ? `is-${look}` : ''}">
	<span class="text">
		<b>{label}</b>
		{#if text}<span>{text}</span>{/if}
	</span>
	<!-- The state word and the switch wrap as one, so the word never stays behind when the switch drops (AF-9). -->
	<span class="state">
		{#if off}
			<InlineStatus inline icon="lock" status="locked" text={off} />
		{:else}
			<InlineStatus inline icon={on ? 'circle-check' : 'circle'} tone={on ? 'right' : 'plain'} status={on ? 'on' : 'off'} text={on ? onWord : offWord} />
		{/if}
		<input class="switch" type="checkbox" role="switch" checked={on} disabled={!!off} onchange={change} />
	</span>
</label>

<style>
	.row {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2) var(--space-3);
		box-sizing: border-box;
		min-block-size: var(--tap-min);
		min-inline-size: 0;
		/* A visible box, as on ChoiceRow, so the whole row reads as the tap target (NFR-27, AF-9). */
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-locked-edge);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
		cursor: pointer;
	}
	.row:has(input:focus-visible),
	.is-focus {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.row:has(input:disabled) {
		cursor: not-allowed;
	}
	.text {
		display: grid;
		gap: var(--space-1);
		flex: 1 1 12rem;
		min-inline-size: 0;
	}
	.state {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2) var(--space-3);
		min-inline-size: 0;
	}
	b {
		font-size: var(--text-lg);
	}
	.switch {
		appearance: none;
		position: relative;
		flex: none;
		box-sizing: border-box;
		inline-size: 3.5rem;
		block-size: 2rem;
		margin: 0;
		border: 0.125rem solid var(--c-text-2);
		border-radius: var(--radius-pill);
		background: var(--c-locked);
		cursor: inherit;
	}
	.switch::before {
		content: '';
		position: absolute;
		inset-block: 0.1875rem;
		inset-inline-start: 0.1875rem;
		box-sizing: border-box;
		inline-size: 1.375rem;
		border: 0.125rem solid var(--c-text);
		border-radius: 50%;
		background: var(--c-surface);
		transition: inset-inline-start var(--dur-fast) var(--ease-out);
	}
	.switch:checked {
		border-color: var(--c-primary-press);
		background: var(--c-primary);
	}
	.switch:checked::before {
		inset-inline-start: calc(100% - 1.5625rem);
	}
	.switch:disabled {
		border-style: dashed;
		border-color: var(--c-locked-edge);
	}
	.switch:disabled::before {
		border-color: var(--c-on-locked);
	}
</style>
