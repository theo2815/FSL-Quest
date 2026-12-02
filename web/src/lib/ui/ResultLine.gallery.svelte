<script lang="ts">
	// Gallery entry of ResultLine: big and small.
	import ResultLine from './ResultLine.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><ResultLine text={t('s57.res', { n: 7, total: 10 })} /><small>big</small></div>
	<div class="cell"><ResultLine text={t('s57.res', { n: 7, total: 10 })} small /><small>small</small></div>
</div>
