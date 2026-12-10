<script lang="ts">
	// The camera frame of Sign Check (design-system.md § Part B; FR-50, FR-51, FR-54). ui draws the slot; the camera
	// itself belongs to signcheck, handed in through the `picture` snippet. There is no guide box (owner, 2026-12-11): the
	// words sit in a solid strip along the bottom edge and never cover the middle. Never a drawn hand (FR-21). The camera-on mark shows the whole time the camera is on. Put it in a CameraStep, which draws "Skip for now" under it.
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';
	import InlineStatus from './InlineStatus.svelte';
	import Loading from './Loading.svelte';
	import StatusChip from './StatusChip.svelte';

	type Props = {
		/** ready: the words to hold the hands in view. hands-seen: the checker sees hands; no try is used yet. signing: the sign asked for. no-hands: no try is used (FR-51). */
		state: 'ready' | 'hands-seen' | 'signing' | 'no-hands' | 'off' | 'getting-ready';
		/** The words in the strip: "Hold your hands where the camera can see them.", "Sign A now", or what happened. */
		text: string;
		/** "Camera on", or "Camera off" when the state is off. */
		camera: string;
		/** "Mirror view" (FR-50); not shown while the camera is off. */
		mirror?: string;
		/** The tries mark: "Try 1 of 3", "No try used". */
		tries?: string;
		/** The live picture, put behind the words. It is mirrored here, by CSS (FR-50); ui draws no video itself, a feature hands in the snippet. */
		picture?: Snippet;
	};
	let { state, text, camera, mirror, tries, picture }: Props = $props();
	const off = $derived(state === 'off');
	const showPicture = $derived(Boolean(picture) && !off && state !== 'getting-ready');
</script>

<div class="cam" class:off class:has-picture={showPicture} data-camera={state}>
	{#if showPicture && picture}<div class="picture" data-camera-picture aria-hidden="true">{@render picture()}</div>{/if}
	<div class="row top">
		{#if mirror && !off}<span class="tag"><Icon name="eye" />{mirror}</span>{/if}
		<StatusChip status={off ? 'camera-off' : 'camera-on'} text={camera} />
	</div>
	<div class="row bottom">
		<div class="strip" data-strip>
			{#if state === 'no-hands'}
				<InlineStatus icon="eye-off" status="no-hands" {text} />
			{:else if state === 'hands-seen'}
				<InlineStatus icon="eye" tone="right" status="hands-seen" {text} />
			{:else if state === 'getting-ready'}
				<Loading {text} />
			{:else}
				{text}
			{/if}
		</div>
		{#if tries}<span class="tag">{tries}</span>{/if}
	</div>
</div>

<style>
	.cam {
		position: relative;
		display: grid;
		grid-template-rows: auto 1fr auto; /* the middle row stays empty: the picture shows there */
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
	.picture {
		position: absolute;
		inset: 0;
		transform: scaleX(-1);
		overflow: hidden;
		border-radius: inherit;
		pointer-events: none;
	}
	.row {
		position: relative;
		z-index: 1;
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
	/* The strip and the tries tag sit in the bottom row, the third grid row, so the middle of the picture stays clear. */
	.bottom {
		grid-row: 3;
		justify-content: center;
	}
	/* Getting ready: a lighter view than the slate camera box, so the wait does not read as a dull dead screen. */
	[data-camera='getting-ready'] {
		background: var(--c-island-1);
		color: var(--c-text);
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
	/* A solid strip, never see-through: --c-on-primary on --c-text stays above 4.5:1 over any picture (NFR-24). */
	.strip {
		flex: 1 1 12rem;
		box-sizing: border-box;
		min-inline-size: 0;
		padding: var(--space-2) var(--space-3);
		border-radius: var(--radius-md);
		background: var(--c-text);
		color: var(--c-on-primary);
		font: var(--weight-strong) var(--text-md) / var(--leading-tight) var(--font-body);
		text-align: center;
	}
	/* Hands seen: the old hands-seen green, with ink words. The no-hands alert and the wait keep the light surface. */
	[data-camera='hands-seen'] .strip {
		background: var(--c-right-fill);
		color: var(--c-text);
	}
	[data-camera='no-hands'] .strip,
	[data-camera='getting-ready'] .strip {
		background: var(--c-surface);
		color: var(--c-text);
		text-align: start;
	}
	.strip :global(.status),
	.strip :global([data-status='loading']) {
		color: inherit;
		justify-content: center;
	}
</style>
