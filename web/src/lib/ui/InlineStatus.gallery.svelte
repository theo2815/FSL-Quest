<script lang="ts">
	// Gallery entry of InlineStatus: plain, right, miss, locked, offline.
	import InlineStatus from './InlineStatus.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell"><InlineStatus icon="shield-check" text={t('s03.law')} /><small>plain</small></div>
	<div class="cell"><InlineStatus tone="right" status="teacher-pass" icon="circle-check" text={t('s61.tpass')} /><small>right</small></div>
	<div class="cell"><InlineStatus tone="miss" status="not-passed" icon="x" text={t('s30b.status', { n: 12 })} /><small>miss</small></div>
	<div class="cell"><InlineStatus tone="locked" icon="lock" text={t('s83c.lockwhy')} /><small>locked</small></div>
	<div class="cell"><InlineStatus tone="offline" icon="wifi-off" text={t('s79c.off')} /><small>offline</small></div>
</div>
