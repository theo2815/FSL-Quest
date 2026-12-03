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
	// The water under the map: two slow layers and a bobbing boat, all decoration. "Pause motion" (S3, WCAG 2.2.2)
	// takes every map animation away: they run only inside `data-motion="on"`, and only under no-preference.
	import type { Snippet } from 'svelte';
	import Button from './Button.svelte';
	import { mapFile } from './map.ts';

	type Props = {
		children?: Snippet;
		/** Still water, palms and flags: the user pressed "Pause motion" (the screen remembers it). */
		paused?: boolean;
		/** The Pause button shows when this and both labels are handed in. */
		onTogglePause?: () => void;
		pauseLabel?: string;
		playLabel?: string;
		/** A small boat bobbing on the water. */
		boat?: boolean;
	};
	let { children, paused = false, onTogglePause, pauseLabel, playLabel, boat = false }: Props = $props();
</script>

<div class="sea" data-motion={paused ? 'off' : 'on'} use:visibleMotion>
	<div class="surface" aria-hidden="true">
		<i class="w1" style:background-image={`url("${mapFile('water-1.svg')}")`}></i>
		<i class="w2" style:background-image={`url("${mapFile('water-2.svg')}")`}></i>
		{#if boat}<img class="boat" src={mapFile('boat.svg')} alt="" />{/if}
	</div>
	{#if onTogglePause && pauseLabel && playLabel}
		<div class="pause">
			<Button label={paused ? playLabel : pauseLabel} icon={paused ? 'play' : 'pause'} kind="second" onclick={onTogglePause} />
		</div>
	{/if}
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
	.w2 { background-position: 160px 64px; }
	.boat { position: absolute; inline-size: clamp(3.5rem, 9vw, 5.5rem); inset-block-end: 3%; inset-inline-start: 4%; }
	.pause { display: flex; justify-content: flex-end; margin-block-end: var(--space-3); }
	@media (prefers-reduced-motion: no-preference) {
		.sea[data-motion='on']:global([data-moving]) .w1 { animation: current 12s ease-in-out infinite alternate; }
		.sea[data-motion='on']:global([data-moving]) .w2 { animation: current 9s ease-in-out infinite alternate-reverse; }
		.sea[data-motion='on']:global([data-moving]) .boat { animation: bob 5s ease-in-out infinite alternate; }
	}
	@keyframes current { from { translate: -14px 0; } to { translate: 14px 0; } }
	@keyframes bob { from { translate: 0 0; rotate: -2deg; } to { translate: 0 -5px; rotate: 2deg; } }
</style>
