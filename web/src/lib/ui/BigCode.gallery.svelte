<script lang="ts">
	// Gallery entry of BigCode: on, off (struck through and said in words), in its box with "Copy code", and bare as in
	// the Code tools sheet.
	import BigCode from './BigCode.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<BigCode label={t('s50.label')} code={t('tc.code')} state={t('s73.on')} copy={t('btn.copy')}>
			<Button kind="second" icon="key-round" label={t('s73.tools')} />
		</BigCode>
		<small>on, with "Copy code"</small>
	</div>
	<div class="cell">
		<BigCode label={t('s50.label')} code={t('tc.code')} copy={t('btn.copy')} />
		<small>on, no state line</small>
	</div>
	<div class="cell">
		<BigCode code={t('tc.code')} off state={t('s74c.off')} />
		<small>off: struck through, said in words</small>
	</div>
	<div class="cell">
		<BigCode label={t('s50.label')} code={t('tc.code')} off state={t('s74c.off')} copy={t('btn.copy')} />
		<small>off, in its box</small>
	</div>
</div>
