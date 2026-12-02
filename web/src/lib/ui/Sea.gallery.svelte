<script lang="ts">
	import Sea from './Sea.svelte';
	import Button from './Button.svelte';
	import svg from '#shared/animations/map/water.svg?raw';
	let { t }: { t: (key: string) => string } = $props();
	let still = $state(false);
</script>

<Sea {still}>
	<div class="swatch"></div>
	<Button label={t('btn.pause')} kind="second" chosen={still} onclick={() => still = !still} />
</Sea>
<p>water.svg · {new TextEncoder().encode(svg).length} B</p>

<style>
	.swatch { height: clamp(10rem, 34vw, 22rem); }
</style>
