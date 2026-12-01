<script lang="ts">
	// Gallery entry of ResultLine: big and small.
	import ResultLine from './ResultLine.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><ResultLine text={t('s57.res')} /><small>big</small></div>
	<div class="cell"><ResultLine text={t('tr.r7')} small /><small>small</small></div>
</div>
