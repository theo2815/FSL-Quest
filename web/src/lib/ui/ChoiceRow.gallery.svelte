<script lang="ts">
	// Gallery entry of ChoiceRow: one of many and many of many; rest, focus, chosen, off with its reason, a second line.
	import ChoiceRow from './ChoiceRow.svelte';
	import Group from './Group.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Group fieldset title={t('s38.lang')} icon="languages">
			<ChoiceRow name="lang" label={t('lang.en')} chosen />
			<ChoiceRow name="lang" label={t('lang.fil')} />
			<ChoiceRow name="lang" label={t('lang.ceb')} />
		</Group>
		<small>one of many: chosen, rest</small>
	</div>
	<div class="cell">
		<ChoiceRow name="focus" label={t('lang.fil')} look="focus" />
		<small>focus</small>
	</div>
	<div class="cell">
		<ChoiceRow type="many" label={t('sg.teacher')} chosen />
		<small>many of many: chosen</small>
	</div>
	<div class="cell">
		<ChoiceRow
			type="many"
			label={t('sg.teacher')}
			sub={{ icon: 'lock', status: 'locked', text: t('s78.locked') }}
		/>
		<small>with a second line</small>
	</div>
	<div class="cell">
		<ChoiceRow
			name="lesson"
			label={t('s81.l3')}
			off
			sub={{ icon: 'circle-check', status: 'assigned', text: t('s81b.already') }}
		/>
		<small>off, with its reason</small>
	</div>
</div>
