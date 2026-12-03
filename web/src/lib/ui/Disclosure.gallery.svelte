<script lang="ts">
	// Gallery entry of Disclosure: closed, and open.
	import Disclosure from './Disclosure.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Disclosure icon="users" label={t('s87.more', { n: 2 })}><p>{t('s87.only')}</p></Disclosure>
		<small>closed</small>
	</div>
	<div class="cell">
		<Disclosure icon="users" label={t('s87.more', { n: 2 })} open><p>{t('s87.only')}</p></Disclosure>
		<small>open</small>
	</div>
</div>
