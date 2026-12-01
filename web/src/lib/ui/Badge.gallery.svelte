<script lang="ts">
	// Gallery entry of Badge: earned and not yet.
	import Badge from './Badge.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Badge earned name={t('badge.first')} rule={t('badge.first.rule')} state={t('badge.earned')} />
		<small>earned</small>
	</div>
	<div class="cell">
		<Badge earned={false} name={t('badge.camera')} rule={t('badge.camera.rule')} state={t('badge.notyet')} />
		<small>not yet</small>
	</div>
</div>
