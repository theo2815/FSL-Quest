<script lang="ts">
	// Gallery entry of ProgressBar: a count, course progress (0, 40 and 100), and the exam's time left.
	import ProgressBar from './ProgressBar.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><ProgressBar value={2} max={5} text={t('s12b.count')} /><small>a count</small></div>
	{#each [0, 40, 100] as n (n)}
		<div class="cell"><ProgressBar value={n} max={100} text={t('s35.p', { n })} /><small>course progress, {n}</small></div>
	{/each}
	<div class="cell"><ProgressBar kind="time" value={760} max={1200} text={t('s56.timebar')} /><small>time left</small></div>
</div>
