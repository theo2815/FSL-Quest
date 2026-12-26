<script lang="ts">
	// Every camera step is one CameraStep (design-system.md § Part B): what it holds, then "Skip for now" under it,
	// never on the camera view and never behind the character (FR-45, NFR-28). A screen cannot forget the skip.
	// Given `actions`, the step's buttons and "Skip for now" share one sticky bar, so both stay in view on a phone;
	// given `row`, the buttons keep their own row above it. With big text on a small phone either way, and a Skip alone,
	// becomes one tight bar pinned to the bottom of the screen (NFR-25, pinned-start-skip).
	import type { ComponentProps, Snippet } from 'svelte';
	import ActionRow from './ActionRow.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import SkipForNow from './SkipForNow.svelte';

	type Props = ComponentProps<typeof SkipForNow> & { children: Snippet; actions?: Snippet; row?: Snippet; height?: number };
	/** height: the pinned bar's height, kept free at the end of the page; 0 while the bar is in its own place. */
	let { children, actions, row, height = $bindable(0), ...skip }: Props = $props();
</script>

<section class="step" class:with-bar={!!actions} data-camera-step>
	{@render children()}
	<!-- The pinned bar has no room for the note, so there it is said above the bar. -->
	{#if skip.note}<div class="note"><InlineStatus icon="info" text={skip.note} /></div>{/if}
	<div class="room" style:--bar="{height}px">
		<div class="bar" bind:offsetHeight={height}>
			{#if actions}
				<ActionRow sticky>{@render actions()}<SkipForNow {...skip} /></ActionRow>
			{:else}
				{#if row}<ActionRow>{@render row()}</ActionRow>{/if}
				<SkipForNow {...skip} />
			{/if}
		</div>
	</div>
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
	.with-bar,
	.room,
	.bar {
		display: contents;
	}
	.note {
		display: none;
	}
	/* Big text on a small phone: under 20em wide, which a 360 px phone is from about 113% text, and upright. At 200% it
	   is only 25em high, so ActionRow's own bar would give up there. Under 18em high even the tight bar would cover
	   half the screen, so all stays in its own place. Fixed, not sticky: the top bar alone can fill the first screen
	   there, and a sticky bar never leaves its own column. An older browser that ties fixed to AppFrame's container
	   shows the bar at the end of the page, as before. */
	@media (width < 20em) and (height >= 18em) and (orientation: portrait) {
		.note {
			display: block;
		}
		.room {
			display: block;
			block-size: var(--bar);
		}
		.bar {
			position: fixed;
			inset-inline: 0;
			inset-block-end: 0;
			z-index: 2;
			display: grid;
			gap: var(--space-2);
			padding: var(--space-2) var(--space-4) calc(var(--space-2) + env(safe-area-inset-bottom, 0px));
			border-block-start: 0.125rem solid var(--c-locked-edge);
			background: var(--c-bg);
		}
		.bar.bar > :global(.actions) {
			position: static;
			gap: var(--space-2);
			padding: 0;
			border: 0;
		}
		.bar :global(.skip .note) {
			display: none;
		}
		/* The room around the words shrinks, never under 48 px (NFR-27), and a Skip with a second line takes the other
		   buttons' text size, so the bar stays under half the screen. */
		.bar.bar :global(button) {
			min-block-size: 48px;
			gap: var(--space-1);
			padding: var(--space-1);
			font-size: var(--text-lg);
		}
		/* A control that gets the keyboard focus is scrolled into view above the bar, never under it. */
		:global(html):has(.bar.bar) {
			scroll-padding-block-end: 15rem;
		}
	}
</style>
