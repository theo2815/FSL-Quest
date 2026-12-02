<script lang="ts">
	// Gallery entry of ErrorState: with one button, with two, and with none.
	import ErrorState from './ErrorState.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<ErrorState title={t('s18b.title')} text={t('s18b.msg')}>
			<Button icon="refresh-cw" label={t('btn.tryagain')} />
		</ErrorState>
		<small>one button</small>
	</div>
	<div class="cell">
		<ErrorState icon="wifi-off" title={t('s18b.title')} text={t('s18b.msg')}>
			<Button icon="refresh-cw" label={t('btn.tryagain')} />
			<Button kind="quiet" label={t('btn.tohome')} />
		</ErrorState>
		<small>two buttons</small>
	</div>
	<div class="cell">
		<ErrorState title={t('s18b.title')} text={t('s18b.msg')} />
		<small>no button: the page gives the way forward</small>
	</div>
</div>
