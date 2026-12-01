<script lang="ts">
	// Gallery entry of Switch: on, off, focus, and off with its reason; the state is said in words beside it.
	import Switch from './Switch.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<Switch label={t('s38.teacher')} text={t('s38.teacher.text')} onWord={t('mark.on')} offWord={t('mark.off')} />
		<small>off</small>
	</div>
	<div class="cell">
		<Switch label={t('s38.teacher')} text={t('s38.teacher.text')} on onWord={t('mark.on')} offWord={t('mark.off')} />
		<small>on</small>
	</div>
	<div class="cell">
		<Switch label={t('s74.join')} on onWord={t('mark.on')} offWord={t('mark.off')} look="focus" />
		<small>focus</small>
	</div>
	<div class="cell">
		<Switch
			label={t('s38.teacher')}
			text={t('s38.teacher.text')}
			onWord={t('mark.on')}
			offWord={t('mark.off')}
			off={t('s38.needacc')}
		/>
		<small>off, with its reason</small>
	</div>
</div>
