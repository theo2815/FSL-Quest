<script lang="ts">
	// Gallery entry of EmptyState: with the character, and without it.
	import EmptyState from './EmptyState.svelte';
	import Button from './Button.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

<!-- Full width in a box, so the laptop picture shows the card's cap. -->
<div class="frames">
	<div class="cell">
		<div class="shot">
			<EmptyState title={t('s35b.title')} icon="star" text={t('s35b.ins')} mascot={{ pose: 'rest', line: t('s35b.bubble') }}>
				<Button kind="go" label={t('btn.start')} />
			</EmptyState>
		</div>
		<small>with the character</small>
	</div>
	<div class="cell">
		<div class="shot">
			<EmptyState title={t('s53b.title')} icon="refresh-cw" text={t('s53b.ins')}>
				<Button kind="second" label={t('btn.tohome')} />
			</EmptyState>
		</div>
		<small>without it</small>
	</div>
</div>
