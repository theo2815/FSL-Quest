<script lang="ts">
	// Gallery entry of ActionRow: one, two and three buttons. Narrow the window to see them stack.
	import ActionRow from './ActionRow.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<h2>one</h2>
<ActionRow><Button kind="go" label={t('btn.start')} /></ActionRow>
<h2>two</h2>
<ActionRow>
	<Button label={t('btn.continue')} />
	<Button kind="quiet" label={t('btn.notnow')} />
</ActionRow>
<h2>three</h2>
<ActionRow>
	<Button label={t('btn.tryagain')} icon="refresh-cw" />
	<Button kind="second" label={t('btn.skip')} icon="skip-forward" />
	<Button kind="quiet" label={t('btn.tohome')} />
</ActionRow>
