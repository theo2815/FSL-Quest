<script lang="ts">
	// Gallery entry of Select: rest, focus and off.
	import Select from './Select.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
	const options = $derived(['btn.start', 'btn.next', 'btn.back'].map((key) => ({ value: key, text: t(key) })));
	const same = { value: 'btn.start', onchange: () => {} };
</script>

<div class="states">
	<div class="cell"><Select label={t('s43.sign')} {options} {...same} /><small>rest</small></div>
	<div class="cell"><Select label={t('s43.sign')} {options} {...same} look="focus" /><small>focus</small></div>
	<div class="cell"><Select label={t('s43.sign')} {options} {...same} off /><small>off</small></div>
</div>
