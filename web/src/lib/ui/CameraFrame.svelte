<script lang="ts">
	// The camera frame of Sign Check (design-system.md § Part B; FR-50, FR-51, FR-54). ui draws the slot; the camera
	// itself belongs to signcheck, handed in through the `picture` snippet. There is no guide box (owner, 2026-12-11): the
	// words sit in a solid strip along the bottom edge and never cover the middle. No drawn hand that teaches or shows a sign (FR-21); the user's own tracked hand may be drawn (FR-135). The camera-on mark shows the whole time the camera is on. Put it in a CameraStep, which draws "Skip for now" under it.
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
		/** "Camera on", or "Camera off" when the state is off or `cameraOff` is set. */
		camera: string;
		/** Getting ready, and the camera is not open yet. */
		cameraOff?: boolean;
		/** "Mirror view" (FR-50); not shown while the camera is off. */
		mirror?: string;
		/** The tries mark: "Try 1 of 3", "No try used". */
		tries?: string;
		/** The live picture, put behind the words. It is mirrored here, by CSS (FR-50); ui draws no video itself, a feature hands in the snippet. */
		picture?: Snippet;
		/** A live bubble (LH-6, FR-50): short words in the top corner of the picture farthest from the hand, under the tags. Never names a sign (FR-41). dark: the room is too dark, also before a try; its longer words take the whole width, so they stay above the middle (dark-room-message-1). */
		bubble?: { words: string; tone: 'hold' | 'cant-see' | 'dark' | 'nice'; corner: 'left' | 'right' } | null;
		/** The hold ring, drawn by signcheck, put beside the signing words; hidden from screen readers, the words carry the meaning. */
		ring?: Snippet;
		/** What a screen reader hears when the live words change, in one polite status region. */
		say?: string;
		/** The frame's element, for a screen that brings it into view. */
		el?: HTMLElement;
	};
	let { state, text, camera, cameraOff = false, mirror, tries, picture, bubble = null, ring, say, el = $bindable() }: Props = $props();
	const BUBBLE_ICON = { hold: 'circle-dot', 'cant-see': 'eye-off', dark: 'eye-off', nice: 'sparkles' } as const;
	const off = $derived(state === 'off');
	const showPicture = $derived(Boolean(picture) && !off && state !== 'getting-ready');
</script>

<div bind:this={el} class="cam" class:off data-camera={state} data-live={(bubble || ring) && !off ? '' : undefined}>
	{#if showPicture && picture}<div class="picture" data-camera-picture aria-hidden="true">{@render picture()}</div>{/if}
	{#if bubble && !off}
		<!-- Not mirrored, so the words read the right way round; the corner comes from the mirrored hand (F-470). -->
		<div class="live-layer {bubble.corner}" class:room={bubble.tone === 'dark'}>
			{#key bubble.words}<div class="live-bubble {bubble.tone}"><InlineStatus icon={BUBBLE_ICON[bubble.tone]} status="live-{bubble.tone}" text={bubble.words} /></div>{/key}
		</div>
	{/if}
	{#if bubble?.tone === 'nice' && !off}
		<!-- A green flash and a few pieces of confetti inside the frame, once (LH-8, F-479); none under reduced motion (F-477). -->
		<div class="live-confetti" aria-hidden="true">{#each [0, 1, 2, 3, 4, 5, 6, 7] as i (i)}<i style:--i={i}></i>{/each}</div>
	{/if}
	{#if say !== undefined}<p class="say" role="status">{say}</p>{/if}
	<div class="row top">
		{#if mirror && !off}<span class="tag"><Icon name="eye" />{mirror}</span>{/if}
		<StatusChip status={off || cameraOff ? 'camera-off' : 'camera-on'} text={camera} />
	</div>
	<div class="row bottom">
		<div class="strip" data-strip>
			{#if state === 'no-hands'}
				<InlineStatus icon="eye-off" status="no-hands" {text} />
			{:else if state === 'hands-seen'}
				<InlineStatus icon="eye" tone="right" status="hands-seen" {text} />
			{:else if state === 'getting-ready'}
				<Loading {text} />
			{:else if ring && state === 'signing'}
				<span class="with-ring"><span class="ring-slot" aria-hidden="true" data-ring>{@render ring()}</span><span>{text}</span></span>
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
	/* The ring sits before the words; it never widens the strip, so the strip and the tries tag keep their line (F-478). */
	.with-ring {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: var(--space-2);
	}
	.ring-slot {
		display: inline-flex;
		flex: none;
	}
	/* The middle row, above the picture: a bubble starts under the tags and never reaches the strip (F-475, F-484). */
	.live-layer {
		position: relative;
		z-index: 1;
		grid-row: 2;
		display: flex;
		align-items: flex-start;
		min-inline-size: 0;
	}
	.live-layer.right {
		justify-content: flex-end;
	}
	/* Solid, with an ink edge, so the words keep their contrast on a bright or a dark picture (NFR-24). */
	.live-bubble {
		box-sizing: border-box;
		max-inline-size: min(100%, max(65%, 11rem));
		padding: var(--space-2) var(--space-3);
		border: 0.125rem solid var(--c-text);
		border-radius: var(--radius-md);
		background: var(--c-surface);
		color: var(--c-text);
		font: var(--weight-strong) var(--text-md) / var(--leading-tight) var(--font-body);
	}
	.live-bubble.dark {
		inline-size: 100%;
		max-inline-size: 100%;
		font-size: var(--text-sm);
	}
	@container app (min-width: 37.5em) {
		.live-bubble.dark {
			font-size: var(--text-md);
		}
	}
	/* A phone with its text at 200%: the tags go one under the other, not a letter a line. The dark message takes the
	   strip's place under the middle: above it there is no room left, and "sign now" cannot work in the dark. */
	@container app (max-width: 15em) {
		.top {
			flex-wrap: wrap;
		}
		.cam:has(.live-bubble.dark) .strip,
		.live-bubble.dark :global(.icon) {
			display: none;
		}
		.live-layer.room {
			align-items: flex-end;
			min-block-size: 12rem;
		}
		.live-bubble.dark {
			padding-inline: var(--space-2);
		}
	}
	.live-bubble.hold,
	.live-bubble.nice {
		background: var(--c-right-fill);
	}
	.live-bubble :global(.status) {
		color: inherit;
	}
	.right .live-bubble {
		transform-origin: top right;
	}
	.left .live-bubble {
		transform-origin: top left;
	}
	/* Pops in once when its words change (NFR-23); under reduced motion it is simply there. */
	@media (prefers-reduced-motion: no-preference) {
		.live-bubble {
			animation: live-pop var(--dur-move) var(--ease-bounce) both;
		}
	}
	@keyframes live-pop {
		from {
			scale: 0.6;
			opacity: 0;
		}
	}
	/* The flash and the confetti are motion only: with reduced motion they are not drawn at all; the bubble says "Nice!". */
	.live-confetti {
		display: none;
	}
	@media (prefers-reduced-motion: no-preference) {
		.live-confetti {
			position: absolute;
			inset: 0;
			display: block;
			overflow: hidden;
			border-radius: inherit;
			pointer-events: none;
			animation: live-flash var(--dur-slow) var(--ease-out) both;
		}
		.live-confetti i {
			position: absolute;
			inset-block-start: 0;
			inset-inline-start: calc(8% + var(--i) * 12%);
			inline-size: 0.5rem;
			block-size: 0.875rem;
			border: 0.0625rem solid var(--c-text);
			border-radius: 0.125rem;
			background: var(--c-island-5);
			opacity: 0;
			animation: live-fall calc(var(--dur-slow) * 1.6) var(--ease-out) calc(var(--i) * 20ms) both;
		}
		.live-confetti i:nth-child(4n + 2) {
			background: var(--c-island-2);
		}
		.live-confetti i:nth-child(4n + 3) {
			background: var(--c-island-3);
		}
		.live-confetti i:nth-child(4n + 4) {
			background: var(--c-right-fill);
		}
	}
	@keyframes live-flash {
		from {
			box-shadow: inset 0 0 0 0.5rem var(--c-right-fill);
		}
		to {
			box-shadow: inset 0 0 0 0 var(--c-right-fill);
		}
	}
	@keyframes live-fall {
		from {
			opacity: 1;
			translate: 0 -1rem;
			rotate: 0deg;
		}
		70% {
			opacity: 1;
		}
		to {
			opacity: 0;
			translate: calc((var(--i) - 3.5) * 0.375rem) 9rem;
			rotate: calc(120deg + var(--i) * 45deg);
		}
	}
	/* Heard, not seen: the bubble and the strip already show the words. */
	.say {
		position: absolute;
		inline-size: 1px;
		block-size: 1px;
		margin: -1px;
		overflow: hidden;
		clip-path: inset(50%);
		white-space: nowrap;
	}
	.strip :global(.status),
	.strip :global([data-status='loading']) {
		color: inherit;
		justify-content: center;
	}
</style>
