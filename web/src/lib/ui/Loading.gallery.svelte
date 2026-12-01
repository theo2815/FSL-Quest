<script lang="ts">
	// Gallery entry of Loading: the turning circle with words (still under reduced motion), and grey blocks.
	import Loading from './Loading.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell"><Loading text={t('s87c.load')} /><small>a turning circle and words</small></div>
	<div class="cell"><Loading text={t('signer.loading')} blocks={3} /><small>grey blocks and words</small></div>
</div>
