<script lang="ts">
	// The one button of the app (design-system.md § Components; NFR-27: 48 px or more). It sits on a solid edge that
	// grows on hover and sinks when pressed. Words come in as props; a screen hands them from the text loader.
	import Icon from './Icon.svelte';

	type Props = {
		label: string;
		/** main (teal), go (the sun game button), second, quiet, warn (a step that cannot be undone, warm, never red). */
		kind?: 'main' | 'go' | 'second' | 'quiet' | 'warn';
		icon?: string;
		/** Only the icon shows; `label` is its name for a screen reader. */
		iconOnly?: boolean;
		/** A second line under the label: the big button. */
		sub?: string;
		off?: boolean;
		/** The words shown while loading, beside a turning circle; the button stays in place but does nothing. */
		loading?: string;
		/** A toggle: true is chosen (stays down, shows a check), false is not. Leave it out for a plain button. */
		chosen?: boolean;
		/** Gallery only: show the hover, focus or pressed look standing still. */
		look?: 'hover' | 'focus' | 'pressed';
		/** The safe choice of a Sheet: the browser focuses it when the sheet opens. */
		autofocus?: boolean;
		/** Set only by SkipForNow: the data-skip mark the skip check reads. */
		skip?: boolean;
		onclick?: () => void;
	};
	let { label, kind = 'main', icon, iconOnly = false, sub, off = false, loading, chosen, look, autofocus, skip, onclick }: Props = $props();
</script>

<!-- Only a Sheet's safe choice sets autofocus: the browser focuses it when the sheet opens (Modern Web Guidance: dialog). -->
<!-- svelte-ignore a11y_autofocus -->
<button
	{autofocus}
	type="button"
	class="btn {kind} {look ? `is-${look}` : ''}"
	class:icon-only={iconOnly && !loading}
	class:big={sub}
	class:is-loading={loading}
	disabled={off}
	aria-disabled={loading ? 'true' : undefined}
	aria-pressed={chosen}
	aria-label={iconOnly && !loading ? label : undefined}
	data-status={loading ? 'loading' : undefined}
	data-skip={skip ? '' : undefined}
	onclick={loading ? undefined : onclick}
>
	{#if loading}
		<!-- A state is an icon and words (NFR-26), so an icon-only button shows its words while it loads. -->
		<span class="spin"><Icon name="circle-dashed" /></span>
		<span>{loading}</span>
	{:else}
		<!-- An icon-only toggle has no room for the check: its fill and its sunk edge say it is chosen (the mockup sheet). -->
		{#if chosen && !iconOnly}<Icon name="check" />{/if}
		{#if icon}<Icon name={icon} />{/if}
		{#if !iconOnly}
			{#if sub}
				<span class="stack"><span>{label}</span><span class="sub">{sub}</span></span>
			{:else}
				<span>{label}</span>
			{/if}
		{/if}
	{/if}
</button>

<style>
	.btn {
		--btn-bg: var(--c-primary);
		--btn-fg: var(--c-on-primary);
		--btn-edge: var(--c-primary-press);
		--edge: var(--press-depth);
		display: inline-flex;
		align-items: center;
		justify-content: center;
		gap: var(--space-2);
		box-sizing: border-box;
		min-block-size: var(--tap-min);
		min-inline-size: var(--tap-min);
		max-inline-size: 100%;
		margin-block-end: var(--press-depth);
		padding: var(--space-2) var(--space-5);
		border: 0.125rem solid transparent;
		border-radius: var(--radius-md);
		background: var(--btn-bg);
		color: var(--btn-fg);
		box-shadow: 0 var(--edge) 0 var(--btn-edge);
		translate: 0 calc(var(--press-depth) - var(--edge)); /* the face moves down as the edge shrinks */
		font: 400 var(--text-lg) / var(--leading-tight) var(--font-display);
		letter-spacing: 0.01em;
		text-align: center;
		text-wrap: balance; /* a two-line label never leaves one word alone (AF-24) */
		overflow-wrap: anywhere;
		hyphens: auto;
		cursor: pointer;
		transition:
			translate var(--dur-fast) var(--ease-out),
			box-shadow var(--dur-fast) var(--ease-out),
			background-color var(--dur-fade),
			color var(--dur-fade);
	}
	.btn :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.btn:is(:focus-visible, .is-focus) {
		outline: var(--focus-ring) solid var(--c-focus);
		outline-offset: var(--focus-gap);
	}
	.go {
		--btn-bg: var(--c-action);
		--btn-fg: var(--c-on-action);
		--btn-edge: var(--c-action-press);
		/* An ink outline: in grey the sun face is 1.44 to 1 on the page, so without it the go button reads as off. */
		border-color: var(--c-text);
	}
	.second,
	.warn {
		--btn-bg: var(--c-surface);
		--btn-fg: var(--c-link);
		--btn-edge: var(--c-primary);
		border-color: var(--c-primary);
	}
	.warn {
		--btn-fg: var(--c-miss);
		--btn-edge: var(--c-miss);
		border-color: var(--c-miss);
	}
	.quiet {
		--btn-bg: color-mix(in srgb, var(--c-bg-2) 60%, transparent); /* a faint pill, so it reads as a button */
		--btn-fg: var(--c-link);
		--edge: 0px;
		margin-block-end: 0;
		box-shadow: none;
		translate: 0;
		text-decoration: underline 0.125rem;
		text-underline-offset: 0.2em;
	}
	.icon-only {
		padding: 0;
		inline-size: var(--tap-min);
	}
	.quiet.icon-only {
		border: 0.0625rem solid var(--c-link);
	}
	.icon-only :global(.icon svg) {
		inline-size: 1.5rem;
		block-size: 1.5rem;
	}
	.big {
		min-block-size: 4.5rem;
		font-size: var(--text-xl);
	}
	.stack {
		display: grid;
		text-align: center;
	}
	.sub {
		font: var(--weight-strong) var(--text-sm) / var(--leading-tight) var(--font-body);
	}

	.btn:is(:hover, .is-hover) {
		--edge: calc(var(--press-depth) + 0.125rem);
	}
	:is(.second, .warn, .quiet):is(:hover, .is-hover, :active, .is-pressed) {
		--btn-bg: var(--c-bg-2);
	}
	.btn:is(:active, .is-pressed) {
		--edge: var(--press-depth-down);
	}
	/* The filled kinds also step toward their edge colour, so a touch screen shows more than a shift. */
	:is(.main, .go):not(:disabled):is(:hover, .is-hover) {
		background: color-mix(in srgb, var(--btn-bg) 70%, var(--btn-edge));
	}
	:is(.main, .go):not(:disabled):is(:active, .is-pressed) {
		background: color-mix(in srgb, var(--btn-bg) 45%, var(--btn-edge));
	}
	.quiet:is(:hover, .is-hover, :active, .is-pressed) {
		--edge: 0px;
	}
	.quiet:is(:active, .is-pressed) {
		--btn-bg: var(--c-bg-2);
		translate: 0 0.125rem;
	}
	/* Chosen (a toggle that is on): it stays pressed down, shows a check and changes its fill. */
	.btn[aria-pressed='true'] {
		--edge: var(--press-depth-down);
		--btn-bg: var(--btn-edge);
	}
	.warn[aria-pressed='true'] {
		--btn-bg: var(--c-miss-fill);
		--btn-fg: var(--c-text);
	}
	:is(.second, .quiet)[aria-pressed='true'] {
		--btn-bg: var(--c-island-1);
		--btn-fg: var(--c-text);
		border-color: var(--c-text);
	}
	/* Off: flat, dashed, locked colours, no hover or press. */
	.btn:disabled {
		--btn-bg: var(--c-locked);
		--btn-fg: var(--c-on-locked);
		box-shadow: none;
		translate: 0;
		border: 0.125rem dashed var(--c-locked-edge);
		text-decoration: none;
		cursor: not-allowed;
	}
	/* Loading: the kind's own colours, a turning circle and the words (still under reduced motion). */
	.is-loading {
		text-decoration: none;
		cursor: progress;
	}
	.spin {
		display: inline-flex;
	}
	@media (prefers-reduced-motion: no-preference) {
		.spin {
			animation: spin 1.2s linear infinite;
		}
	}
	@keyframes spin {
		to {
			rotate: 1turn;
		}
	}
</style>
