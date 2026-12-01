<script lang="ts">
	// Gallery entry of StatusChip: every state, with a real line for each.
	import StatusChip, { type ChipStatus } from './StatusChip.svelte';

	let { t }: { t: (key: string) => string } = $props();

	const lines: Record<ChipStatus, string> = {
		offline: 'chip.offline',
		'backed-up': 'chip.backedup',
		waiting: 'chip.waiting',
		'on-phone': 'chip.onphone',
		'ready-offline': 's52.ready',
		'needs-internet': 's10.need',
		'camera-on': 'cam.on',
		'camera-off': 'cam.off',
		published: 's79b.pub',
		practice: 's37.mark',
		'time-left': 's56.time',
		'last-minute': 's56g.time'
	};
</script>

<div class="states">
	{#each Object.entries(lines) as [status, key] (status)}
		<div class="cell"><StatusChip status={status as ChipStatus} text={t(key)} /><small>{status}</small></div>
	{/each}
</div>
