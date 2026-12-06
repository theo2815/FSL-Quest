<script lang="ts" module>
	export type Tab = {
		label: string;
		icon: string;
		/** This page. */
		current?: boolean;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		onselect?: () => void;
	};
</script>

<script lang="ts">
	// The main tabs (Home, Practice, Progress, Settings), held by AppFrame. Bottom tabs on a phone, a rail with the word
	// under the icon from 37.5em, the word beside the icon from 64em (design-system.md § Components).
	// A tab is a callback, not an address: a screen never moves itself; the app's wiring gives each tab its address.
	import Icon from './Icon.svelte';

	let { label, tabs }: { label: string; tabs: Tab[] } = $props();
</script>

<nav class="tabs" aria-label={label}>
	{#each tabs as tab (tab.label)}
		<button
			type="button"
			class={tab.look ? `is-${tab.look}` : ''}
			aria-current={tab.current ? 'page' : undefined}
			onclick={tab.onselect}
		>
			<span class="pill"><Icon name={tab.icon} /></span>
			<span class="word">{tab.label}</span>
		</button>
	{/each}
</nav>

<style>
	.tabs {
		display: flex;
		/* No gap and a thin edge: each word gets its whole quarter, so "Pagsasanay" (77 px) fits on one line from 320 px. */
		padding: var(--space-1) var(--space-1) calc(var(--space-1) + env(safe-area-inset-bottom, 0px));
		border-block-start: 0.125rem solid var(--c-locked-edge);
		background: var(--c-surface);
	}
	button {
		flex: 1 1 0;
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: var(--space-1);
		box-sizing: border-box;
		min-inline-size: 0; /* 4 equal shares are 66 px or more even at 320 px and 200% text; a 3rem floor would not fit */
		min-block-size: var(--tap-min);
		margin: 0;
		/* No side padding on a phone: every pixel of a quarter of 360 px goes to the word ("Pagsasanay"). */
		padding: var(--space-1) 0;
		border: 0;
		border-radius: var(--radius-md);
		background: none;
		color: var(--c-text-2);
		font: var(--weight-strong) var(--text-sm) / var(--leading-tight) var(--font-body);
		text-align: center;
		overflow-wrap: anywhere;
		hyphens: auto;
		cursor: pointer;
		transition: translate var(--dur-fast) var(--ease-out);
	}
	/* The pill is 4rem wide when there is room and shrinks to the icon at large text, so 4 tabs fit 320 px at 200%. */
	.pill {
		display: grid;
		place-items: center;
		box-sizing: border-box;
		inline-size: min(100%, 4rem);
		padding-block: var(--space-1);
		border-radius: var(--radius-pill);
		transition: background-color var(--dur-fade);
	}
	/* Room for two lines under every icon, so the bar keeps one height and the icons stay in line in every language
	   ("Mga Setting"). A break inside a word is the last resort: only a word wider than the whole tab (under 320 px, or
	   large text) breaks, which beats a bar that scrolls sideways. */
	.word {
		display: block;
		max-inline-size: 100%;
		min-block-size: calc(2em * var(--leading-tight));
	}
	button:is(:hover, .is-hover) .pill {
		background: var(--c-bg-2);
	}
	/* The ring hugs the tab, so the first and last tab keep their whole ring inside the thin edge of the bar. */
	button:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: 0;
	}
	button:is(:active, .is-pressed) {
		translate: 0 0.125rem;
	}
	/* Pressed: a darker pill than hover, on this page's tab too. */
	button:is(:active, .is-pressed) .pill {
		background: var(--c-sea-deep);
	}
	/* This page: the sea pill and the dark word. */
	button[aria-current='page'] {
		color: var(--c-text);
	}
	button[aria-current='page'] .pill {
		background: var(--c-island-1);
	}

	@container app (min-width: 37.5em) {
		.tabs {
			flex-direction: column;
			box-sizing: border-box;
			inline-size: 6.5rem;
			block-size: 100%;
			padding: var(--space-4) var(--space-2);
			border-block-start: 0;
			border-inline-end: 0.125rem solid var(--c-locked-edge);
		}
		button {
			flex: none;
			padding-block: var(--space-2);
		}
		.word {
			min-block-size: 0;
		}
	}
	@container app (min-width: 64em) {
		.tabs {
			inline-size: 14rem;
		}
		button {
			flex-direction: row;
			gap: var(--space-3);
			padding: var(--space-2);
			font-size: var(--text-md);
			text-align: start;
		}
		.pill {
			inline-size: 3.5rem;
		}
	}
</style>
