<script lang="ts">
	// Gallery entry of ProgressBar: a count, course progress (0, 40 and 100), and the exam's time left.
	import ProgressBar from './ProgressBar.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><ProgressBar value={2} max={5} text={t('s12b.count')} /><small>a count</small></div>
	<div class="cell"><ProgressBar value={0} max={100} text={t('s35.p0')} /><small>course progress, none</small></div>
	<div class="cell"><ProgressBar value={40} max={100} text={t('s35.p40')} /><small>course progress</small></div>
	<div class="cell"><ProgressBar value={100} max={100} text={t('s35.p100')} /><small>course progress, all</small></div>
	<div class="cell"><ProgressBar kind="time" value={760} max={1200} text={t('s56.timebar')} /><small>time left</small></div>
</div>
