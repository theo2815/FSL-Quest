<script lang="ts" module>
	// Each moving piece sleeps when scrolled away or the tab is hidden.
	export function visibleMotion(node: HTMLElement) {
		let visible = false;
		function update() {
			node.toggleAttribute('data-moving', visible && !document.hidden);
		}
		const observer = new IntersectionObserver(([entry]) => {
			visible = entry.isIntersecting;
			update();
		});
		observer.observe(node);
		document.addEventListener('visibilitychange', update);
		return { destroy() {
			observer.disconnect();
			document.removeEventListener('visibilitychange', update);
		} };
	}
</script>

<script lang="ts">
	import type { Snippet } from 'svelte';
	import water from '#shared/animations/map/water.svg?url';
	let { children, still = false }: { children?: Snippet; still?: boolean } = $props();
</script>

<div class="sea" class:still use:visibleMotion>
	<div class="surface" aria-hidden="true"><i style:background-image={`url("${water}")`}></i></div>
	{@render children?.()}
</div>

<style>
	.sea {
		position: relative;
		isolation: isolate;
		background: linear-gradient(155deg, #b9e8ce, #71ccbe 40%, #44b5b5 78%, #319fa8);
		border-radius: var(--radius-lg);
		padding: clamp(12px, 3vw, 40px);
	}
	.surface { position: absolute; inset: 0; z-index: -1; clip-path: inset(0 round var(--radius-lg)); contain: paint; }
	i { position: absolute; inset: 0 -32px; background-repeat: repeat; background-size: 320px 128px; }
	.still { --map-play: paused; }
	@media (prefers-reduced-motion: no-preference) {
		:global([data-moving]):not(.still) i { animation: current 12s ease-in-out infinite alternate; }
	}
	@keyframes current { to { transform: translateX(28px); } }
</style>
