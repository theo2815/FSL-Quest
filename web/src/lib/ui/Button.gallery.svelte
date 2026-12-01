<script lang="ts">
	// Gallery entry of Button: every kind in every state. Hover, focus and pressed are shown standing still (`look`).
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();

	const kinds = [
		['main', 'btn.continue'],
		['go', 'btn.start'],
		['second', 'btn.tryagain'],
		['quiet', 'btn.notnow'],
		['warn', 'btn.remove']
	] as const;
	const looks = ['hover', 'focus', 'pressed'] as const;
</script>

{#each kinds as [kind, key] (kind)}
	<h2>{kind}</h2>
	<div class="states">
		<div class="cell"><Button {kind} label={t(key)} /><small>rest</small></div>
		{#each looks as look (look)}
			<div class="cell"><Button {kind} label={t(key)} {look} /><small>{look}</small></div>
		{/each}
		<div class="cell"><Button {kind} label={t(key)} off /><small>off</small></div>
		<div class="cell"><Button {kind} label={t(key)} loading={t('signer.loading')} /><small>loading</small></div>
		<div class="cell"><Button {kind} label={t('btn.half')} icon="timer" chosen={false} /><small>toggle, not chosen</small></div>
		<div class="cell"><Button {kind} label={t('btn.half')} icon="timer" chosen /><small>chosen</small></div>
	</div>
{/each}

<h2>icon only</h2>
<div class="states">
	<div class="cell"><Button kind="quiet" iconOnly icon="arrow-left" label={t('btn.back')} /><small>rest · {t('btn.back')}</small></div>
	{#each looks as look (look)}
		<div class="cell"><Button kind="quiet" iconOnly icon="arrow-left" label={t('btn.back')} {look} /><small>{look}</small></div>
	{/each}
	<div class="cell"><Button kind="quiet" iconOnly icon="arrow-left" label={t('btn.back')} off /><small>off</small></div>
	<div class="cell"><Button iconOnly icon="arrow-left" label={t('btn.back')} loading={t('signer.loading')} /><small>loading</small></div>
	<div class="cell"><Button kind="second" iconOnly icon="pause" label={t('btn.pause')} chosen /><small>chosen · {t('btn.pause')}</small></div>
</div>

<h2>big, with a second line</h2>
<div class="states">
	<div class="cell"><Button kind="second" icon="globe" label={t('lang.fil')} sub={t('lang.fil.sub')} /><small>rest</small></div>
	<div class="cell"><Button kind="second" icon="globe" label={t('lang.ceb')} sub={t('lang.ceb.sub')} look="focus" /><small>focus</small></div>
	<div class="cell"><Button kind="go" label={t('lang.en')} sub={t('lang.en.sub')} /><small>game colour</small></div>
</div>
