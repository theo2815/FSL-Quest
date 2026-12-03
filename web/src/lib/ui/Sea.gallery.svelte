<script lang="ts">
	import Sea from './Sea.svelte';
	import { MAP_FILES } from './map.ts';
	const sizes = import.meta.glob<string>('#shared/animations/map/*.svg', { query: '?raw', eager: true, import: 'default' });
	let { t }: { t: (key: string) => string } = $props();
	let paused = $state(false);
	const pieces = Object.entries(MAP_FILES).filter(([, f]) => f.kind !== 'island');
	const bytes = (name: string) => {
		const svg = Object.entries(sizes).find(([p]) => p.endsWith(`/${name}`))?.[1] ?? '';
		return new TextEncoder().encode(svg).length;
	};
</script>

<div class="states">
	<div class="cell">
		<Sea {paused} onTogglePause={() => (paused = !paused)} pauseLabel={t('s10.motion.pause')} playLabel={t('s10.motion.play')} boat>
			<div class="swatch"></div>
		</Sea>
		<small>moving, with the Pause motion button (press it to pause)</small>
	</div>
	<div class="cell">
		<Sea paused onTogglePause={() => {}} pauseLabel={t('s10.motion.pause')} playLabel={t('s10.motion.play')} boat>
			<div class="swatch"></div>
		</Sea>
		<small>paused: still water, the button says Play motion</small>
	</div>
</div>
<ul>
	{#each pieces as [name, file] (name)}
		<li>{name} · {bytes(name)} B{file.stand_in ? ' · stand-in' : ''}</li>
	{/each}
</ul>

<style>
	.states { display: grid; gap: var(--space-5); }
	.cell { display: grid; gap: var(--space-2); }
	.swatch { block-size: clamp(8rem, 26vw, 16rem); }
	ul { display: flex; flex-wrap: wrap; gap: .4em 1.5em; padding: 0; list-style: none; font-variant-numeric: tabular-nums; }
</style>
