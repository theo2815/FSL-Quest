<script lang="ts">
	// Gallery entry of SkipForNow, each in a CameraStep (which always draws it): plain, hover, focus, pressed; with a
	// second line; with a note said first; as the main button; in the sticky bar beside the step's button (AF-6). There
	// is no off state to show.
	import Button from './Button.svelte';
	import CameraStep from './CameraStep.svelte';

	let { t }: { t: (key: string, slots?: Record<string, string | number>) => string } = $props();

	const looks = ['hover', 'focus', 'pressed'] as const;
</script>

<div class="states">
	<div class="cell"><CameraStep label={t('btn.skip')}><p>{t('s18a.ins')}</p></CameraStep><small>plain</small></div>
	{#each looks as look (look)}
		<div class="cell"><CameraStep label={t('btn.skip')} {look}><p>{t('s18a.ins')}</p></CameraStep><small>{look}</small></div>
	{/each}
	<div class="cell">
		<CameraStep label={t('btn.skip')} sub={t('s56.skipsub')}><p>{t('s56f.msg')}</p></CameraStep>
		<small>with a second line</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')} sub={t('s30.skipsub')} note={t('s30.note')}><p>{t('s19.word', { sign: 'K' })}</p></CameraStep>
		<small>with the note said first</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')} main><p>{t('s18b.ins')}</p></CameraStep>
		<small>as the main button</small>
	</div>
	<div class="cell">
		<CameraStep label={t('btn.skip')}>
			<p>{t('s19.ins')}</p>
			{#snippet actions()}<Button kind="go" icon="play" label={t('btn.start')} />{/snippet}
		</CameraStep>
		<small>in the sticky bar, with the step's button</small>
	</div>
</div>
