<script lang="ts">
	// The section links of a class page (Class work, Leaderboard, My results; a teacher's Work, Students, Results).
	// The current one has the NavTabs look: the sea pill, dark words and a bold ring inside its edge, so it shows in grey
	// and in forced colours, and a screen reader hears "current page". A grid above the content on a phone and a tablet
	// (two columns on a phone, so long Cebuano words never stack four chips in a column); a side list beside it from
	// 64em of AppFrame. Like a tab, a link is a callback: a screen never moves itself.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	type Link = { label: string; icon?: string; current?: boolean; onselect?: () => void };
	type Props = {
		/** The list's name, such as "Class sections". */
		label: string;
		links: Link[];
		/** The section's content, beside the list on a laptop. */
		children?: Snippet;
	};
	let { label, links, children }: Props = $props();
</script>

<div class="subpage">
	<nav class="subnav" aria-label={label}>
		{#each links as link (link.label)}
			<button type="button" aria-current={link.current ? 'page' : undefined} onclick={link.onselect}>
				{#if link.icon}<Icon name={link.icon} />{/if}
				<span>{link.label}</span>
			</button>
		{/each}
	</nav>
	{#if children}<div class="body">{@render children()}</div>{/if}
</div>

<style>
	.subpage,
	.body {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		align-content: start;
		min-inline-size: 0;
	}
	.subnav {
		display: grid;
		/* 140 px columns: the longest word, "Leaderboard" (94 px), fits beside its icon, two columns from 320 px. */
		grid-template-columns: repeat(auto-fill, minmax(min(100%, 8.75rem), 1fr));
		gap: var(--space-2);
	}
	button {
		display: flex;
		align-items: center;
		gap: var(--space-1);
		box-sizing: border-box;
		max-inline-size: 100%;
		min-block-size: var(--tap-min);
		margin: 0;
		padding-inline: var(--space-2);
		border: 0;
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--weight-strong) var(--text-md) / var(--leading-tight) var(--font-body);
		text-align: start;
		overflow-wrap: anywhere;
		hyphens: auto;
		cursor: pointer;
	}
	button:hover {
		background: var(--c-bg-2);
	}
	button[aria-current='page'] {
		outline: 0.1875rem solid var(--c-primary);
		outline-offset: -0.1875rem;
		background: var(--c-island-1);
		color: var(--c-text);
	}
	/* After the current look, so the focus ring wins on the current link too. */
	button:focus-visible {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	@container app (min-width: 64em) {
		.subpage:has(> .body) {
			grid-template-columns: 13rem minmax(0, 1fr);
			gap: var(--space-6);
			align-items: start;
		}
		.subpage:has(> .body) .subnav {
			grid-template-columns: minmax(0, 1fr);
		}
	}
</style>
