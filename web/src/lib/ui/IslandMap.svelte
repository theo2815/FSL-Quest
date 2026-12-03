<script lang="ts">
	// The quest map's layout (IM-8, route variant): the islands it is handed, in lesson order, on the sea. One island
	// per row in a zig-zag on a phone; two per row, staggered, from 40em of its own width (S4): on SCR-10 at 1366 px the
	// map is about 43em wide beside the rail and the side panel (IM-9). A dotted sea route joins
	// them, drawn from where the islands really are. The page scrolls up and down only. Tab order is lesson order.
	import type { Snippet } from 'svelte';
	import Sea from './Sea.svelte';

	type Props = {
		/** The islands, in lesson order. */
		children: Snippet;
		paused?: boolean;
		onTogglePause?: () => void;
		pauseLabel?: string;
		playLabel?: string;
	};
	let { children, paused = false, onTogglePause, pauseLabel, playLabel }: Props = $props();

	let map: HTMLElement;
	let route = $state('');

	$effect(() => {
		function draw() {
			const box = map.getBoundingClientRect();
			// The middle of each island's art: the route runs under the art and shows only on the water between.
			const points = Array.from(map.children, el => el.firstElementChild?.getBoundingClientRect())
				.filter((r): r is DOMRect => !!r)
				.map(r => [r.left + r.width / 2 - box.left, r.top + r.height / 2 - box.top].map(Math.round));
			route = points
				.map(([x, y], i) => {
					if (i === 0) return `M${x} ${y}`;
					const [px, py] = points[i - 1];
					const mid = Math.round((py + y) / 2);
					return `C${px} ${mid} ${x} ${mid} ${x} ${y}`;
				})
				.join(' ');
		}
		const observer = new ResizeObserver(draw);
		observer.observe(map);
		return () => observer.disconnect();
	});
</script>

<Sea {paused} {onTogglePause} {pauseLabel} {playLabel} boat>
	<div class="wrap">
		<svg class="route" aria-hidden="true"><path d={route} /></svg>
		<div class="map" bind:this={map}>{@render children()}</div>
	</div>
</Sea>

<style>
	.wrap { position: relative; container-type: inline-size; }
	.route { position: absolute; inset: 0; inline-size: 100%; block-size: 100%; overflow: visible; }
	path { fill: none; stroke: var(--c-surface); stroke-width: 5; stroke-linecap: round; stroke-dasharray: 1 13; opacity: .85; }
	.map { position: relative; display: grid; row-gap: var(--space-4); }
	.map > :global(*) { inline-size: min(72%, 17rem); justify-self: start; align-self: start; }
	.map > :global(:nth-child(even)) { justify-self: end; }
	@container (min-width: 40em) {
		.map { grid-template-columns: 1fr 1fr; column-gap: var(--space-6); row-gap: var(--space-2); }
		.map > :global(*) { inline-size: min(100%, 19rem); justify-self: center; }
		.map > :global(:nth-child(even)) { justify-self: center; margin-block-start: 9rem; }
	}
</style>
