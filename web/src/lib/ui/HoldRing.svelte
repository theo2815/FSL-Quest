<script lang="ts">
	// The hold ring: the time left in the signing window, in seconds (FR-44). Never a percent, a score or an accuracy
	// (FR-52): the ring is only drawn, and the words say the seconds.
	type Props = {
		/** The share of the window used, 0 to 1. It only draws the ring; it is never shown as a number. */
		used: number;
		/** The time left in words: "2 s left". */
		text: string;
	};
	let { used, text }: Props = $props();
</script>

<span class="hold"><span class="ring" aria-hidden="true" style:--used="{Math.min(Math.max(used, 0), 1) * 360}deg"></span>{text}</span>

<style>
	.hold {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		font: 400 var(--text-md) / var(--leading-tight) var(--font-display);
		font-variant-numeric: tabular-nums;
		overflow-wrap: anywhere;
	}
	.ring {
		flex: none;
		inline-size: 4.5rem;
		block-size: 4.5rem;
		border-radius: 50%;
		/* The sun part is the time left: it shrinks clockwise as the seconds count down (AF-22). */
		background: conic-gradient(var(--c-text) var(--used), var(--c-action) 0);
		mask-image: radial-gradient(closest-side, transparent 66%, var(--c-text) 68%); /* only the mask's alpha counts */
	}
</style>
