<script lang="ts">
	import Island from './Island.svelte';
	import Sea from './Sea.svelte';
	import Button from './Button.svelte';
	const assets = import.meta.glob<string>('#shared/animations/map/*.svg', { query: '?raw', eager: true, import: 'default' });
	let { t }: { t: (key: string) => string } = $props();
	let still = $state(false);
</script>

<Sea {still}>
	<div class="islands">
		<Island name={t('s10.l1')} word={t('mark.notstarted')} bao />
		<Island name={t('s10.l2')} word={t('mark.locked')} opens={t('s10.opens.l1')} />
	</div>
	<Button label={t('btn.pause')} kind="second" chosen={still} onclick={() => still = !still} />
</Sea>
<ul>
	{#each Object.entries(assets) as [path, svg] (path)}
		<li>{path.split('/').pop()} · {new TextEncoder().encode(svg).length} B</li>
	{/each}
</ul>

<style>
	.islands { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 17rem), 1fr)); gap: var(--space-5); align-items: center; padding-block: var(--space-3); }
	ul { display: flex; flex-wrap: wrap; gap: .4em 1.5em; padding: 0; list-style: none; font-variant-numeric: tabular-nums; }
</style>
