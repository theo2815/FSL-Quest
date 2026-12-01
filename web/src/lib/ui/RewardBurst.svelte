<script lang="ts">
	// The reward burst (design-system.md § Part B; NFR-23): it pops in once and stops; under reduced motion it is the
	// same still picture from the start. The words carry the meaning, never the motion or a sound.
	import Icon from './Icon.svelte';

	type Props = {
		/** The big word: "Passed!". */
		word: string;
		/** The line under it: "The camera saw A." */
		line?: string;
		icon?: string;
		/** Gallery only: the still picture that reduced motion shows. */
		still?: boolean;
	};
	let { word, line, icon = 'sparkles', still = false }: Props = $props();
</script>

<div class="burst" class:still>
	<div class="face">
		<Icon name={icon} />
		<span class="word">{word}</span>
		{#if line}<span class="line">{line}</span>{/if}
	</div>
</div>

<style>
	.burst {
		position: relative;
		display: grid;
		place-items: center;
		justify-self: stretch; /* a width that does not wait on the face, so the face's % padding has a fixed base */
		box-sizing: border-box;
		max-inline-size: 100%;
		padding: var(--space-6) var(--space-4);
		isolation: isolate;
		overflow: clip; /* the rays never cover nearby text */
	}
	/* Decoration only: sun rays behind the card. */
	.burst::before {
		content: '';
		position: absolute;
		inset: 0;
		z-index: -1;
		margin: auto;
		block-size: min(100%, 20rem); /* fits both ways, so the rays never make the burst overflow */
		max-inline-size: 100%;
		aspect-ratio: 1;
		border-radius: 50%;
		background: repeating-conic-gradient(var(--c-action) 0 12deg, transparent 12deg 24deg);
		mask-image: radial-gradient(closest-side, var(--c-text) 55%, transparent); /* only the mask's alpha counts */
	}
	.face {
		display: grid;
		justify-items: center;
		gap: var(--space-1);
		box-sizing: border-box;
		max-inline-size: 100%;
		/* The side padding gives way in a narrow card at big text (SCR-31 at 320 px and 200%), so the face still fits. */
		padding: var(--space-4) min(var(--space-5), 10%);
		border: 0.1875rem solid var(--c-text);
		border-radius: var(--radius-lg);
		background: var(--c-surface);
		color: var(--c-text);
		box-shadow: 0 var(--press-depth) 0 var(--c-text);
		text-align: center;
	}
	.face :global(.icon svg) {
		inline-size: 2.5rem;
		block-size: 2.5rem;
	}
	.word {
		font: 400 var(--text-3xl) / var(--leading-tight) var(--font-display);
		overflow-wrap: anywhere;
		hyphens: auto;
	}
	.line {
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
	}
	/* Once, never looping (no iteration count is set). */
	@media (prefers-reduced-motion: no-preference) {
		.burst:not(.still) .face {
			animation: pop var(--dur-slow) var(--ease-bounce) both;
		}
		.burst:not(.still)::before {
			animation: rays 1.2s var(--ease-out) both;
		}
	}
	@keyframes pop {
		from {
			scale: 0.6;
			opacity: 0;
		}
	}
	@keyframes rays {
		from {
			rotate: -40deg;
			scale: 0.7;
			opacity: 0;
		}
	}
</style>
