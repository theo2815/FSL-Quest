<script lang="ts">
	// The camera frame of Sign Check (design-system.md § Part B; FR-50, FR-51, FR-54). In S1 it never turns a camera
	// on: the view is a still grey box. The hand guide is a plain box, never a drawn hand (FR-21). The camera-on mark
	// shows the whole time the camera is on. Put it in a CameraStep, which draws "Skip for now" under it.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import Loading from './Loading.svelte';
	import StatusChip from './StatusChip.svelte';

	type Props = {
		/** ready: the guide box. signing: the hold ring in `children`. no-hands: no try is used (FR-51). */
		state: 'ready' | 'signing' | 'no-hands' | 'off' | 'getting-ready';
		/** The words in the guide box: "Hold your hands inside this box", "Sign A now", or what happened. */
		text: string;
		/** "Camera on", or "Camera off" when the state is off. */
		camera: string;
		/** "Mirror view" (FR-50); not shown while the camera is off. */
		mirror?: string;
		/** The tries mark: "Try 1 of 3", "No try used". */
		tries?: string;
		/** The bottom corner: the HoldRing while signing. */
		children?: Snippet;
	};
	let { state, text, camera, mirror, tries, children }: Props = $props();
	const off = $derived(state === 'off');
</script>

<div class="cam" class:off data-camera={state}>
	<div class="row top">
		{#if mirror && !off}<span class="tag"><Icon name="eye" />{mirror}</span>{/if}
		<StatusChip status={off ? 'camera-off' : 'camera-on'} text={camera} />
	</div>
	<div class="guide">
		{#if state === 'no-hands'}
			<span class="alert"><InlineStatus icon="eye-off" status="no-hands" {text} /></span>
		{:else if state === 'getting-ready'}
			<span class="alert"><Loading {text} /></span>
		{:else}
			{text}
		{/if}
	</div>
	<div class="row bottom">
		{@render children?.()}
		{#if tries}<span class="tag">{tries}</span>{/if}
	</div>
</div>

<style>
	.cam {
		display: grid;
		grid-template-rows: auto 1fr auto;
		gap: var(--space-3);
		box-sizing: border-box;
		inline-size: 100%;
		min-inline-size: 0;
		aspect-ratio: 4 / 3; /* grows taller when the text is large: no overflow is set, so nothing is cut */
		padding: var(--space-3);
		border-radius: var(--radius-lg);
		background: var(--c-text-2);
		color: var(--c-on-primary);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.row {
		display: flex;
		flex-wrap: wrap;
		justify-content: space-between;
		align-items: center;
		gap: var(--space-2);
		min-inline-size: 0;
	}
	/* The two tags stay on one line (FR-50, FR-54): in a narrow frame or a long language each wraps its own words. */
	.top {
		flex-wrap: nowrap;
	}
	/* The bottom row is centred in every state: the hold ring sits bottom centre, where a signer looking at their hands
	   still sees it, and the tries tag keeps one place from ready to signing. */
	.bottom {
		justify-content: center;
	}
	/* Getting ready: a lighter view than the slate camera box, so the wait does not read as a dull dead screen. */
	[data-camera='getting-ready'] {
		background: var(--c-island-1);
		color: var(--c-text);
	}
	[data-camera='getting-ready'] .guide {
		border-color: var(--c-text);
	}
	.tag {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		box-sizing: border-box;
		max-inline-size: 100%;
		padding: var(--space-1) var(--space-3);
		border-radius: var(--radius-pill);
		background: var(--c-text);
		color: var(--c-on-primary);
		font: var(--weight-strong) var(--text-sm) / var(--leading-tight) var(--font-body);
	}
	.tag :global(.icon svg) {
		inline-size: 1.25em;
		block-size: 1.25em;
	}
	.guide {
		display: grid;
		place-items: center;
		align-self: stretch;
		box-sizing: border-box;
		margin-inline: var(--space-3);
		/* No min-block-size: one would replace the automatic minimum, and long words would spill out of the box. */
		padding: var(--space-5) var(--space-3);
		border: 0.1875rem dashed var(--c-on-primary);
		border-radius: var(--radius-lg);
		font-weight: var(--weight-strong);
		text-align: center;
	}
	.off .guide {
		border-color: var(--c-locked-edge);
	}
	.alert {
		display: block;
		box-sizing: border-box;
		max-inline-size: 100%;
		padding: var(--space-2) var(--space-3);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		text-align: start;
	}
	.alert :global(.status),
	.alert :global([data-status]) {
		color: var(--c-text);
	}
</style>
