<script lang="ts">
	// Gallery entry of ProgressBar: a count, course progress (0, 40 and 100), and the exam's time left under the
	// countdown chip that names it, as TopBar shows it.
	import ProgressBar from './ProgressBar.svelte';
	import StatusChip from './StatusChip.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><ProgressBar value={2} max={5} text={t('s12b.count')} /><small>a count</small></div>
	{#each [0, 40, 100] as n (n)}
		<div class="cell"><ProgressBar value={n} max={100} text={t('s35.p', { n })} /><small>course progress, {n}</small></div>
	{/each}
	<div class="cell">
		<StatusChip status="time-left" text={t('s56.time', { time: '12:40' })} />
		<ProgressBar kind="time" value={760} max={1200} text={t('s56.timebar')} />
		<small>time left, under its chip</small>
	</div>
</div>
