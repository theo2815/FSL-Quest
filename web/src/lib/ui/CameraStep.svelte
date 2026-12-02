<script lang="ts">
	// Every camera step is one CameraStep (design-system.md § Part B): what it holds, then "Skip for now" under it,
	// never on the camera view and never behind the character (FR-45, NFR-28). A screen cannot forget the skip.
	// Given `actions`, the step's buttons and "Skip for now" share one sticky bar, so both stay in view on a phone.
	import type { ComponentProps, Snippet } from 'svelte';
	import ActionRow from './ActionRow.svelte';
	import SkipForNow from './SkipForNow.svelte';

	let { children, actions, ...skip }: ComponentProps<typeof SkipForNow> & { children: Snippet; actions?: Snippet } = $props();
</script>

<section class="step" class:with-bar={!!actions} data-camera-step>
	{@render children()}
	{#if actions}
		<ActionRow sticky>{@render actions()}<SkipForNow {...skip} /></ActionRow>
	{:else}
		<SkipForNow {...skip} />
	{/if}
</section>

<style>
	.step {
		display: grid;
		gap: var(--space-4);
		inline-size: 100%;
		min-inline-size: 0;
	}
	/* With the bar, the step lends its box to the column (the same gap), so the bar can stick over the whole column,
	   not only over the step, which on a phone starts below the demo. */
	.with-bar {
		display: contents;
	}
</style>
