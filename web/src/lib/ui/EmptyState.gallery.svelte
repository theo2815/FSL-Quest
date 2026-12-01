<script lang="ts">
	// Gallery entry of EmptyState: with the character, and without it.
	import EmptyState from './EmptyState.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<div class="states">
	<div class="cell">
		<EmptyState title={t('s35b.title')} icon="play" text={t('s35b.ins')} mascot={{ pose: 'rest', line: t('s35b.bubble') }}>
			<Button kind="go" label={t('btn.start')} />
		</EmptyState>
		<small>with the character</small>
	</div>
	<div class="cell">
		<EmptyState title={t('s36b.title')} icon="refresh-cw" text={t('s53b.ins')}>
			<Button kind="second" label={t('btn.tohome')} />
		</EmptyState>
		<small>without it</small>
	</div>
</div>
