<script lang="ts">
	// SCR-17 Camera refused or not found (F-13, F-14; FR-45, FR-46, NFR-28): two of the three camera failures, each with
	// how to fix it, "Try again" and "Skip for now", so a broken camera is never a dead end. In an exam (SCR-56) it says
	// the timer keeps running, shows no character, and makes "Skip for now" the main way on (the clock is running).
	// The website shows only its own fix for a blocked camera; the phone steps stay in the text file for Android.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { skipWords, withBao } from './main.ts';
	import type { CameraProblemEvents, CameraProblemState } from './CameraProblemScreen.state.ts';

	let { state, onClose, onTryAgain, onSkip }: { state: CameraProblemState } & CameraProblemEvents = $props();
	const exam = $derived(state.header.run === 'exam');
</script>

{#snippet bao()}<Mascot use="camera-unavailable" line={t('s17.bubble')} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen mascot={withBao(state.header) ? bao : undefined}>
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} main={exam} onskip={onSkip}>
			{#if state.problem === 'refused'}
				<h2>{t('s17a.title')}</h2>
				<Facts items={[{ icon: 'globe', text: t('s17.web') }]} />
				{@render timer()}
				<Instruction icon="skip-forward" text={t('s17a.ins')} />
			{:else}
				<h2>{t('s17b.title')}</h2>
				<p>{t('s17b.msg')}</p>
				{@render timer()}
				<Instruction icon="skip-forward" text={t('s17b.ins')} />
			{/if}
			<ActionRow><Button kind={exam ? 'second' : 'go'} icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} /></ActionRow>
		</CameraStep>
	</CardScreen>
</AppFrame>

{#snippet timer()}
	{#if state.header.timer}<InlineStatus icon="timer" status="time-left" text={t('s56d.timer')} />{/if}
{/snippet}

<style>
	h2,
	p {
		margin: 0;
	}
	h2 {
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
</style>
