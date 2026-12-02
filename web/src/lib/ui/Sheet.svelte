<script lang="ts">
	// A sheet: the browser's own modal <dialog> (Modern Web Guidance: dialog). A bottom sheet under 37.5em, a centred
	// dialog above. It closes with Esc, the back gesture or a tap outside; the browser keeps the focus inside it and
	// gives it back on close. The safe choice gets the focus: give its Button `autofocus`. Its host screen opens it.
	import type { Snippet } from 'svelte';

	type Props = {
		/** Shown while true. The host sets it; `onclose` says when the user closed it. */
		open: boolean;
		title: string;
		onclose?: () => void;
		children?: Snippet;
		/** The buttons: an ActionRow's worth, the safe one with `autofocus`. */
		actions?: Snippet;
	};
	let { open, title, onclose, children, actions }: Props = $props();
	const id = $props.id();
	let dialog: HTMLDialogElement;

	$effect(() => {
		if (open && !dialog.open) dialog.showModal();
		if (!open && dialog.open) dialog.close();
	});

	// shortcut: a tap outside closes it through `closedby`, which Safari lacks; this pointer test stands in there
	// (Modern Web Guidance: dialog, fallback). Drop it when Safari supports closedby.
	let pressedOutside = false;
	const outside = (e: PointerEvent) => {
		const r = dialog.getBoundingClientRect();
		return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
	};
	const fallback = typeof HTMLDialogElement !== 'undefined' && !('closedBy' in HTMLDialogElement.prototype);
</script>

<dialog
	bind:this={dialog}
	class="sheet"
	{...{ closedby: 'any' }}
	aria-labelledby={id}
	onclose={() => onclose?.()}
	onpointerdown={fallback ? (e) => (pressedOutside = outside(e)) : undefined}
	onpointerup={fallback ? (e) => pressedOutside && outside(e) && dialog.close() : undefined}
>
	<h1 class="title" {id}>{title}</h1>
	{@render children?.()}
	{#if actions}<div class="actions">{@render actions()}</div>{/if}
</dialog>

<style>
	.sheet {
		box-sizing: border-box;
		inline-size: min(100% - 2 * var(--space-4), 30rem);
		max-inline-size: none;
		max-block-size: calc(100dvh - 2 * var(--space-4));
		--pad-end: var(--space-5);
		padding: var(--space-5) var(--space-5) var(--pad-end);
		border: 0.1875rem solid var(--c-text);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		box-shadow: 0 var(--press-depth) 0 var(--c-text);
		overflow-wrap: anywhere;
		hyphens: auto;
		scroll-padding-block-end: 9rem; /* a focused field scrolls into view above the sticky buttons */
	}
	/* Only while open: a display on a closed dialog would show it. */
	.sheet[open] {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-3);
	}
	.sheet:modal {
		overscroll-behavior: contain;
	}
	.sheet::backdrop {
		background: color-mix(in srgb, var(--c-text) 60%, transparent);
		overflow: hidden;
		overscroll-behavior: contain;
	}
	.title {
		margin: 0;
		font: 400 var(--text-xl) / var(--leading-tight) var(--font-display);
		text-wrap: balance;
	}
	/* The buttons stack at full width, the main one first, so no label wraps beside another (AF-5). The area sticks to
	   the bottom of a sheet that scrolls, so the safe choice ("Not now") is always in view. It covers the sheet's
	   bottom padding too, so no scrolled line shows under the buttons. */
	.actions {
		position: sticky;
		inset-block-end: calc(-1 * var(--pad-end));
		z-index: 1;
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-3);
		margin-block-end: calc(-1 * var(--pad-end));
		padding-block: var(--space-2) var(--pad-end);
		background: var(--c-surface);
	}
	/* A short screen keeps the buttons in their own place: there they would cover most of the sheet. */
	@media (height < 30em) {
		.actions {
			position: static;
		}
	}
	/* A bottom sheet on a phone: the full width, at the bottom, in reach of the thumb. */
	@media (width < 37.5em) {
		.sheet {
			inline-size: 100%;
			max-block-size: calc(100dvh - var(--space-7));
			margin-block-end: 0;
			--pad-end: calc(var(--space-5) + env(safe-area-inset-bottom, 0px));
			border-block-end: 0;
			border-end-start-radius: 0;
			border-end-end-radius: 0;
			box-shadow: none;
		}
	}
	@media (prefers-reduced-motion: no-preference) {
		.sheet[open] {
			animation: rise var(--dur-move) var(--ease-out);
		}
	}
	@keyframes rise {
		from {
			translate: 0 1rem;
			opacity: 0;
		}
	}
</style>
