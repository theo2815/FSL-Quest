<script lang="ts">
	// Stars for a lesson, 0 to 3 of 3 (FR-57), always with the words ("2 of 3 stars"): the icons are decoration.
	import Icon from './Icon.svelte';

	let { count, text, small = false, big = false }: { count: 0 | 1 | 2 | 3; text: string; small?: boolean; big?: boolean } = $props();
</script>

<span class="stars" class:small class:big>
	<span class="row" aria-hidden="true">
		{#each [1, 2, 3] as n (n)}
			<span class={n <= count ? 'on' : 'off'}><Icon name="star" /></span>
		{/each}
	</span>
	<span>{text}</span>
</span>

<style>
	.stars {
		display: inline-flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-2);
		font-weight: var(--weight-strong);
		overflow-wrap: anywhere;
	}
	.row {
		display: inline-flex;
		gap: var(--space-1);
	}
	.row :global(.icon svg) {
		inline-size: 2rem;
		block-size: 2rem;
	}
	.small .row :global(.icon svg) {
		inline-size: 1.5rem;
		block-size: 1.5rem;
	}
	/* The lesson summary's stars (SCR-24a, OS-12): size only. */
	.big {
		font-size: var(--text-lg);
	}
	/* 48 px, never wider than a fifth of the screen, so three fit inside a card at 320 px and 200% text (SCR-15b). */
	.big .row :global(.icon svg) {
		inline-size: min(3rem, 20vw);
		block-size: min(3rem, 20vw);
	}
	.on {
		display: inline-flex;
		color: var(--c-text);
	}
	.on :global(svg) {
		fill: var(--c-action);
	}
	.off {
		display: inline-flex;
		color: var(--c-text-2);
	}
	/* The big stars pop in once, one after another; never looping, and still under reduced motion (AF-19). */
	@media (prefers-reduced-motion: no-preference) {
		.big .on {
			animation: pop var(--dur-slow) var(--ease-bounce) both;
		}
		.big .on:nth-child(2) {
			animation-delay: 150ms;
		}
		.big .on:nth-child(3) {
			animation-delay: 300ms;
		}
	}
	@keyframes pop {
		from {
			scale: 0.4;
			opacity: 0;
		}
	}
</style>
