<script lang="ts">
	// The quest map's layout (IM-8, route variant): the islands it is handed, in lesson order, on the sea. One island
	// per row in a zig-zag on a phone; two per row, staggered, from 40em of its own width (S4): on SCR-10 at 1366 px the
	// map is about 43em wide beside the rail and the side panel (IM-9). A dotted sea route joins
	// them, drawn from where the islands really are. The page scrolls up and down only. Tab order is lesson order.
	// The chart variant (IM-11, Home): the four course islands on still water, 2 by 2 at every width, no route and no
	// boat. A locked island's "Opens ..." line stays in its button's name; the screen says the rule once under the chart.
	import type { Snippet } from 'svelte';
	import Sea from './Sea.svelte';

	type Props = {
		/** The islands, in lesson order. */
		children: Snippet;
		paused?: boolean;
		onTogglePause?: () => void;
		pauseLabel?: string;
		playLabel?: string;
		/** Home's light sea chart: still, 2 by 2. */
		chart?: boolean;
	};
	let { children, paused = false, onTogglePause, pauseLabel, playLabel, chart = false }: Props = $props();

	let map: HTMLElement;
	let route = $state('');

	$effect(() => {
		if (chart) return;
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

<Sea paused={paused || chart} onTogglePause={chart ? undefined : onTogglePause} {pauseLabel} {playLabel} boat={!chart}>
	<div class="wrap">
		{#if !chart}<svg class="route" aria-hidden="true"><path d={route} /></svg>{/if}
		<div class="map" class:chart bind:this={map}>{@render children()}</div>
	</div>
</Sea>

<style>
	.wrap { position: relative; container-type: inline-size; }
	.route { position: absolute; inset: 0; inline-size: 100%; block-size: 100%; overflow: visible; }
	path { fill: none; stroke: var(--c-surface); stroke-width: 5; stroke-linecap: round; stroke-dasharray: 1 13; opacity: .85; }
	.map { position: relative; display: grid; row-gap: var(--space-4); }
	.map > :global(*) { inline-size: min(72%, 17rem); justify-self: start; align-self: start; }
	.map > :global(:nth-child(even)) { justify-self: end; }
	.chart { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-3); }
	.chart > :global(*), .chart > :global(:nth-child(even)) { inline-size: min(100%, 17rem); justify-self: center; }
	/* A narrow cell: the mark's icon goes above its word before a word breaks (Filipino "Hindi pa nasisimulan"). */
	.chart :global(.label) { padding-inline: var(--space-2); }
	.chart :global(.mark) { flex-wrap: wrap; justify-content: center; }
	/* Seen once under the chart, still read out with each locked island. */
	.chart :global(.opens) { position: absolute; inline-size: 1px; block-size: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
	/* Too narrow for two islands' labels without breaking a word (a 320 px phone; 200% text, NFR-25): one column. */
	@container (max-width: 17.5em) {
		.chart { grid-template-columns: minmax(0, 1fr); }
	}
	@container (min-width: 40em) {
		.map:not(.chart) { grid-template-columns: 1fr 1fr; column-gap: var(--space-6); row-gap: var(--space-2); }
		.map:not(.chart) > :global(*) { inline-size: min(100%, 19rem); justify-self: center; }
		.map:not(.chart) > :global(:nth-child(even)) { justify-self: center; margin-block-start: 9rem; }
	}
</style>
