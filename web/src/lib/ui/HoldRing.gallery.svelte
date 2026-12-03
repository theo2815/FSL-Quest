<script lang="ts">
	// Gallery entry of HoldRing: the time left in seconds, never a percent. On a screen it sits in the CameraFrame.
	import HoldRing from './HoldRing.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><HoldRing used={0} text={t('s20.time', { s: 3 })} /><small>the full window: all sun</small></div>
	<div class="cell"><HoldRing used={1 / 3} text={t('s20.time', { s: 2 })} /><small>a third used: the sun part is the time left</small></div>
	<div class="cell"><HoldRing used={2 / 3} text={t('s20.time', { s: 1 })} /><small>the last second</small></div>
</div>
