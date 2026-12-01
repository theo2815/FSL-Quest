<script lang="ts">
	// The shell of every screen: the top bar, the screen's content and, on a main screen, the tabs (design-system.md
	// § Components). One navigation, three layouts, taken from the frame's own width in em, so they also follow the
	// text size: bottom tabs under 37.5em, a rail from 37.5em, a rail and the side panel beside the content from 64em.
	import type { Snippet } from 'svelte';

	type Props = {
		/** The TopBar. */
		top?: Snippet;
		/** The NavTabs of a main screen; a lesson, a form or a sheet has none. */
		nav?: Snippet;
		/** A side panel (the character, a hint): above the content, beside it from 64em. */
		side?: Snippet;
		children: Snippet;
	};
	let { top, nav, side, children }: Props = $props();
</script>

<div class="app">
	<div class="frame" class:tabs={nav}>
		{@render top?.()}
		<main class="main" class:has-side={side}>
			{#if side}<div class="side">{@render side()}</div>{/if}
			<div class="content">{@render children()}</div>
		</main>
		{#if nav}<div class="nav">{@render nav()}</div>{/if}
	</div>
</div>

<style>
	.app {
		container: app / inline-size;
	}
	.frame {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		grid-template-rows: auto 1fr auto;
		grid-template-areas: 'top' 'main' 'nav';
		min-block-size: 100dvh;
		background: var(--c-bg);
		color: var(--c-text);
	}
	.frame > :global(header) {
		grid-area: top;
	}
	.main {
		grid-area: main;
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-5);
		align-content: start;
		min-inline-size: 0;
		padding: var(--space-4);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.side,
	.content {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		align-content: start;
		min-inline-size: 0;
	}
	/* Bottom tabs on a phone: they stay in reach at the bottom of the screen. */
	.nav {
		grid-area: nav;
		position: sticky;
		inset-block-end: 0;
		min-inline-size: 0;
	}

	@container app (min-width: 37.5em) {
		.frame.tabs {
			grid-template-columns: auto minmax(0, 1fr);
			grid-template-rows: auto 1fr;
			grid-template-areas: 'nav top' 'nav main';
		}
		.nav {
			position: static;
		}
	}
	@container app (min-width: 64em) {
		.main.has-side {
			grid-template-columns: minmax(0, 1fr) 20rem;
			align-items: start;
		}
		.side {
			grid-column: 2;
			grid-row: 1;
			padding: var(--space-4);
			border-radius: var(--radius-lg);
			background: var(--c-bg-2);
		}
	}
</style>
