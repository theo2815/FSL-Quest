<script lang="ts">
	// SCR-23 After "Skip for now" (F-13; FR-32): the lesson counts as Completed, not Mastered; the next lesson still
	// opens, and Sign Check can be done later from the quest map or Practice. The camera is off; not a camera step.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import type { SkippedEvents, SkippedState } from './SkippedScreen.state.ts';

	let { state, onClose, onContinue }: { state: SkippedState } & SkippedEvents = $props();
</script>

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot pose="skip" line={t('s23.bubble')} />{/snippet}
		<h2>{t('s23.title')}</h2>
		<InlineStatus icon="circle-check" status="completed" text={t('s23.status', { n: state.lesson })} />
		<Facts
			items={[
				{ icon: 'star', text: t('s23.msg') },
				{ icon: 'map', text: t('s23.later') }
			]}
		/>
		<Instruction icon="arrow-right" text={t('s23.ins')} />
		<ActionRow><Button kind="go" icon="arrow-right" label={t('btn.continue')} onclick={onContinue} /></ActionRow>
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
