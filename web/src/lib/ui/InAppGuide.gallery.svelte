<script lang="ts">
	// Gallery entry of InAppGuide: in an app where the button opens the browser and in one with the steps only, each
	// before a camera step (brief) and after a camera problem or in the first-visit sheet.
	import InAppGuide, { type InAppKey } from './InAppGuide.svelte';

	let { t }: { t: (key: InAppKey) => string } = $props();
	const url = 'https://example.com/lesson/alphabet-1';
</script>

<div class="states">
	<div class="cell"><InAppGuide {t} {url} browser={{ opens: false }} /><small>steps only, such as on an iPhone</small></div>
	<div class="cell"><InAppGuide {t} {url} browser={{ opens: true }} /><small>with the button, such as Facebook on Android</small></div>
	<div class="cell"><InAppGuide {t} {url} brief browser={{ opens: false }} /><small>before a camera step, steps only</small></div>
	<div class="cell"><InAppGuide {t} {url} brief browser={{ opens: true }} /><small>before a camera step, with the button</small></div>
</div>
