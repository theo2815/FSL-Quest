<script lang="ts">
	// Gallery entry of CardScreen, inside AppFrame with a long title: with the character (beside the card at 1366 px)
	// and without it.
	import AppFrame from './AppFrame.svelte';
	import CardScreen from './CardScreen.svelte';
	import TopBar from './TopBar.svelte';
	import Instruction from './Instruction.svelte';
	import ActionRow from './ActionRow.svelte';
	import Button from './Button.svelte';
	import Mascot from './Mascot.svelte';

	let { t }: { t: (key: string) => string } = $props();
</script>

{#snippet card()}
	<h2>{t('s04.title')}</h2>
	<Instruction icon="pencil" text={t('s04.ins')} />
	<p>{t('s04.why')}</p>
	<ActionRow><Button icon="check" label={t('s04.save')} /></ActionRow>
{/snippet}

<div class="frames">
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'back', label: t('btn.back') }} />{/snippet}
				<CardScreen>
					{#snippet mascot()}<Mascot line={t('s08.bubble')} />{/snippet}
					{@render card()}
				</CardScreen>
			</AppFrame>
		</div>
		<small>with the character</small>
	</div>
	<div class="cell">
		<div class="shot">
			<AppFrame>
				{#snippet top()}<TopBar title={t('s08.title')} exit={{ kind: 'back', label: t('btn.back') }} />{/snippet}
				<CardScreen>{@render card()}</CardScreen>
			</AppFrame>
		</div>
		<small>without the character</small>
	</div>
</div>

<style>
	h2 {
		margin: 0;
		font: 400 var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	p {
		margin: 0;
	}
</style>
