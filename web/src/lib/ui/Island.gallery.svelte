<script lang="ts">
	import Island from './Island.svelte';
	import { MAP_FILES, islandArt } from './map.ts';
	import Sea from './Sea.svelte';
	const sizes = import.meta.glob<string>('#shared/animations/map/**/*.svg', { query: '?raw', eager: true, import: 'default' });
	let { t }: { t: (key: string) => string } = $props();
	const art = (n: number) => islandArt('fsl-alphabet', n);
	const islands = Object.entries(MAP_FILES).filter(([, f]) => f.kind === 'island');
	const bytes = (name: string) => {
		const svg = Object.entries(sizes).find(([p]) => p.endsWith(`/${name}`))?.[1] ?? '';
		return new TextEncoder().encode(svg).length;
	};
</script>

<Sea>
	<div class="states">
		<div class="cell"><Island status="not-started" word={t('mark.notstarted')} name={t('s10.l1')} art={art(1)} next={t('mark.next')} prop="flag" bao /><small>not started, your next island, Bao, flag</small></div>
		<div class="cell"><Island status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} art={art(2)} prop="palm" /><small>in progress, palm</small></div>
		<div class="cell"><Island status="completed" word={t('mark.completed')} name={t('s10.l1')} art={art(1)} /><small>completed</small></div>
		<div class="cell"><Island status="mastered" word={t('mark.mastered')} name={t('s10.l3')} art={art(3)} prop="palm" /><small>mastered</small></div>
		<div class="cell"><Island status="locked" word={t('mark.locked')} name={t('s10.l2')} art={art(2)} opens={t('s10.opens.l1')} prop="palm" /><small>locked: mist, says what opens it</small></div>
		<div class="cell"><Island status="not-started" word={t('mark.notstarted')} name={t('s10.challenge')} art="challenge.svg" needsInternet={t('s10.need')} /><small>Challenge, needs internet once</small></div>
		<div class="cell"><Island status="locked" word={t('mark.locked')} name={t('s10.final')} art="final-quest.svg" opens={t('s10.opens.all')} /><small>Final Quest, locked</small></div>
		<div class="cell"><Island status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} art={art(4)} look="hover" /><small>hover</small></div>
		<div class="cell"><Island status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} art={art(5)} look="focus" /><small>focus, on water</small></div>
		<div class="cell"><Island status="in-progress" word={t('mark.inprogress')} name={t('s10.l2')} art={art(6)} look="pressed" /><small>pressed</small></div>
	</div>
</Sea>
<ul>
	{#each islands as [name, file] (name)}
		<li>{name} · {bytes(name)} B{file.stand_in ? ' · stand-in' : ''}</li>
	{/each}
</ul>

<style>
	.states { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 16rem), 1fr)); gap: var(--space-5); }
	.cell { display: grid; justify-items: center; align-content: start; gap: var(--space-2); }
	small { padding: 0 var(--space-2); border-radius: var(--radius-sm); background: var(--c-bg); }
	ul { display: flex; flex-wrap: wrap; gap: .4em 1.5em; padding: 0; list-style: none; font-variant-numeric: tabular-nums; overflow-wrap: anywhere; }
</style>
