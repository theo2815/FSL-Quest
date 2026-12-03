<script lang="ts">
	// Gallery entry of Stars: 0 to 3 of 3, small and big.
	import Stars from './Stars.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><Stars count={0} text={t('s35b.title')} /><small>0</small></div>
	<div class="cell"><Stars count={1} text={t('stars.1')} /><small>1</small></div>
	<div class="cell"><Stars count={2} text={t('stars.2')} /><small>2</small></div>
	<div class="cell"><Stars count={3} text={t('stars.3')} /><small>3</small></div>
	<div class="cell"><Stars count={2} text={t('stars.2')} small /><small>small</small></div>
	<div class="cell"><Stars count={3} text={t('stars.3')} big /><small>big</small></div>
</div>
