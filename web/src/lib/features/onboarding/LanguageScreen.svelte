<script lang="ts">
	// SCR-01 Text language: the first screen on a fresh install (F-01; FR-15, FR-16, FR-18). One tap picks and goes on.
	import { LANGS, t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import type { LanguageEvents } from './LanguageScreen.state.ts';

	let { onPick }: LanguageEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<TopBar title={t('brand')} />{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot use="welcome" line={t('s01.bubble')} />{/snippet}
		<h2>{t('s01.title')}</h2>
		<Instruction icon="languages" text={t('s01.ins')} />
		<!-- Three equal choices: one column at every width, never a row of 2 and 1. -->
		<div class="langs">
			{#each LANGS as lang (lang)}
				<Button kind="second" label={t(`lang.${lang}`)} sub={t(`lang.${lang}.sub`)} onclick={() => onPick(lang)} />
			{/each}
		</div>
		<InlineStatus icon="settings" text={t('s01.later')} />
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	.langs {
		display: grid;
		gap: var(--space-3);
	}
</style>
