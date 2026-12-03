<script lang="ts">
	// The buttons at the end of a screen or a card: stacked full width on a phone, side by side when there is room.
	// The first button is the main way forward, so it is first in reading and tab order.
	import type { Snippet } from 'svelte';

	type Props = {
		children: Snippet;
		/** The sticky bar: the row stays at the bottom of the screen while a long page scrolls under it. */
		sticky?: boolean;
		/** Each button starts from the width of its own words, so a long label stays on one line beside a short one. */
		fit?: boolean;
	};
	let { children, sticky = false, fit = false }: Props = $props();
</script>

<div class="actions" class:sticky class:fit>{@render children()}</div>

<style>
	.actions {
		display: flex;
		flex-wrap: wrap;
		/* A taller neighbour (Skip with its note) never stretches a button. */
		align-items: flex-start;
		gap: var(--space-3);
	}
	/* Each button takes a share of the row and wraps to its own full-width line when the row is under about 2 x 14rem. */
	/* On a laptop a button stops at 24rem: a full-width button there reads as a banner, not a button. So the row stays
	   left aligned with one fixed gap. The class is doubled to beat Button's own max-inline-size in any CSS order. */
	.actions.actions > :global(*) {
		flex: 1 1 14rem;
		max-inline-size: 24rem;
	}
	/* Fit: a phone still stacks them, since their words do not fit side by side there (AF-47). */
	.actions.fit > :global(*) {
		flex-basis: auto;
	}
	/* Sticky, not fixed: at the end of the page the bar is back in its own place, so it never hides the last line. It
	   sits on the page background (a card's fill inside a card) with the bottom tabs' top line (NavTabs).
	   shortcut: it sticks to the bottom edge of the screen, so on a main screen the bottom tabs would cover it; give it
	   the tabs' height as an offset when a screen with tabs needs the bar. */
	.sticky {
		position: sticky;
		inset-block-end: 0;
		z-index: 1;
		padding-block: var(--space-3) calc(var(--space-3) + env(safe-area-inset-bottom, 0px));
		border-block-start: 0.125rem solid var(--c-locked-edge);
		background: var(--bar-bg, var(--c-bg)); /* a card hands in its own fill (CardScreen) */
	}
	/* A row that gets the keyboard focus is scrolled into view above the bar, never under it. */
	:global(html):has(.sticky) {
		scroll-padding-block-end: 10rem;
	}
	/* On a short screen (a phone on its side, a big zoom) the bar would cover most of it: it stays in its own place. */
	@media (height < 30em) {
		.sticky {
			position: static;
		}
	}
</style>
