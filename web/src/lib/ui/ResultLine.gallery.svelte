<script lang="ts">
	// Gallery entry of ResultLine: big and small.
	import ResultLine from './ResultLine.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states wide">
	<div class="cell"><ResultLine text={t('s57.res', { n: 7, total: 10 })} /><small>big</small></div>
	<div class="cell"><ResultLine text={t('s57.res', { n: 7, total: 10 })} small /><small>small</small></div>
</div>

<style>
	/* Full width, as on the screens that show it big (SCR-57a, SCR-58a), not the gallery's narrow default cell (AF-20, audit L1146). */
	.states.wide {
		grid-template-columns: minmax(0, 1fr);
	}
</style>
