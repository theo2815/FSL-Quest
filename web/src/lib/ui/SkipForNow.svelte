<script lang="ts">
	// "Skip for now" (FR-45, NFR-28): on every camera step, always shown, always works, with the camera on, off,
	// refused or broken. It has no off state and no loading state: there is no prop for either. CameraStep draws it.
	import Button from './Button.svelte';
	import Icon from './Icon.svelte';

	type Props = {
		/** "Skip for now". */
		label: string;
		/** A second line on the button: "Counts as not passed", "Saved as Skipped (camera)". */
		sub?: string;
		/** A line said before the button: "In the Final Quest, a skip counts as not passed." */
		note?: string;
		/** The main button of the step (when the camera cannot be used). */
		main?: boolean;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onskip?: () => void;
	};
	let { label, sub, note, main = false, look, onskip }: Props = $props();
</script>

<div class="skip">
	{#if note}<p class="note"><Icon name="info" /><span>{note}</span></p>{/if}
	<Button skip kind={main ? 'main' : 'second'} icon="skip-forward" {label} {sub} {look} onclick={onskip} />
</div>

<style>
	.skip {
		display: grid;
		justify-items: stretch;
		gap: var(--space-2);
	}
	/* One width for Skip on every camera step: the step's own button width, capped as in ActionRow, so the stack never
	   jumps between a full-width button and a shrink-wrapped one. */
	.skip > :global(button) {
		max-inline-size: 24rem;
	}
	.note {
		display: flex;
		align-items: flex-start;
		gap: var(--space-1);
		margin: 0;
		color: var(--c-text-2);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
</style>
