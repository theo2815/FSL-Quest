<script lang="ts">
	// The hold ring (LH-6, F-459; FR-50): fills while the hand matches the asked sign and is held, full when the judge's
	// hold run reaches holdMs. A feature hands it into CameraFrame's `ring` slot. The fraction comes from the judge's own
	// per-frame result through the live feed; it is a drawing value only, never text, state, a log or a store (FR-41,
	// FR-52). One CSS property per frame, no reactive state; the fill eases in CSS, only without reduced motion.
	import type { LiveFeed } from './signchecker.ts';

	let { feed }: { feed: LiveFeed | null } = $props();
	let svg: SVGSVGElement | undefined = $state();

	// The same feed handed in again with a new cue must not run the effect again: its clean-up would blank a filling ring.
	const live = $derived(feed);

	$effect(() => {
		const el = svg;
		if (!el || !live) return;
		const off = live.onFrame((f) => el.style.setProperty('--ring', String(Math.min(1, Math.max(0, f.ring || 0)))));
		return () => {
			off();
			el.style.setProperty('--ring', '0');
		};
	});
</script>

<svg bind:this={svg} class="hold-ring" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
	<circle class="track" cx="12" cy="12" r="9" pathLength="1" />
	<circle class="fill" cx="12" cy="12" r="9" pathLength="1" />
</svg>

<style>
	.hold-ring {
		--ring: 0;
		flex: none;
		inline-size: 1.5em;
		block-size: 1.5em;
		rotate: -90deg; /* the fill starts at the top */
	}
	circle {
		fill: none;
		stroke-width: 3.5;
	}
	.track {
		stroke: var(--c-on-primary);
		stroke-opacity: 0.35;
	}
	.fill {
		stroke: var(--c-right-fill);
		stroke-dasharray: 1;
		stroke-dashoffset: calc(1 - var(--ring));
	}
	@media (prefers-reduced-motion: no-preference) {
		.fill {
			transition: stroke-dashoffset var(--dur-fast) linear;
		}
	}
</style>
