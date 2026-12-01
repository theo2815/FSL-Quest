<script lang="ts">
	// Gallery entry of Group: a section with an icon title and a hint, and a group of choices (a fieldset).
	import Group from './Group.svelte';
	import InlineStatus from './InlineStatus.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Group title={t('s38.teach')} icon="graduation-cap" hint={t('s38.keep')}>
			<p>{t('s38.teacher.text')}</p>
		</Group>
		<small>a section with a hint</small>
	</div>
	<div class="cell">
		<Group fieldset title={t('s38.lang')} icon="languages">
			<InlineStatus icon="info" status="fsl" text={t('s38.fsl')} />
		</Group>
		<small>a group of choices</small>
	</div>
</div>

<style>
	p {
		margin: 0;
	}
</style>
