<script lang="ts">
	// Gallery entry of ActionRow: one, two and three buttons, two that fit (each starts from its own words' width), then
	// the sticky bar under a long list (AF-5). Narrow the window to see them stack; scroll to see the bar stay in view
	// and the last row come out above it. The letters are sample values.
	import ActionRow from './ActionRow.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
	const letters = 'ABCDEFGHIJKLMNOP'.split('');
</script>

<h2>one</h2>
<ActionRow><Button kind="go" label={t('btn.start')} /></ActionRow>
<h2>two</h2>
<ActionRow>
	<Button label={t('btn.continue')} />
	<Button kind="quiet" label={t('btn.notnow')} />
</ActionRow>
<h2>fit</h2>
<ActionRow fit>
	<Button kind="go" icon="log-in" label={t('btn.signup')} />
	<Button kind="quiet" label={t('btn.notnow')} />
</ActionRow>
<h2>three</h2>
<ActionRow>
	<Button label={t('btn.tryagain')} icon="refresh-cw" />
	<Button kind="second" label={t('btn.skip')} icon="skip-forward" />
	<Button kind="quiet" label={t('btn.tohome')} />
</ActionRow>
<h2>sticky</h2>
<div class="page">
	<ol>
		{#each letters as letter (letter)}<li>{letter}</li>{/each}
	</ol>
	<ActionRow sticky>
		<Button kind="go" icon="play" label={t('btn.start')} />
		<Button kind="second" icon="skip-forward" label={t('btn.skip')} />
	</ActionRow>
</div>

<style>
	.page {
		display: grid;
		gap: var(--space-4);
	}
	ol {
		display: grid;
		gap: var(--space-4);
		margin: 0;
		padding-inline-start: 1.5em;
		font-weight: var(--weight-strong);
	}
</style>
