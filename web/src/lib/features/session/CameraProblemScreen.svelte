<script lang="ts">
	// SCR-17 Camera problem (F-13, F-14; FR-45, FR-46, NFR-28): four problems (refused, missing, in-use, blocked), each
	// with how to fix it; blocked has only "Skip for now", while the others have "Try again" and "Skip for now", so a
	// broken camera is never a dead end. In an exam (SCR-56) it says the timer keeps running, shows no character, and
	// makes "Skip for now" the main way on (the clock is running). The website shows only its own fix for a refused
	// camera; the phone steps stay in the text file for Android. Inside another app's browser the way out of it stands in
	// for a fix that would not help there, and beside a cause that may be true (in-use); not in an exam, which goes on
	// where it was started.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import CameraStep from '#lib/ui/CameraStep.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Facts from '#lib/ui/Facts.svelte';
	import { inAppBrowser } from '#lib/ui/inapp.ts';
	import InAppGuide from '#lib/ui/InAppGuide.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import Button from '#lib/ui/Button.svelte';
	import SessionTop from './SessionTop.svelte';
	import { skipWords, withBao } from './main.ts';
	import type { CameraProblemEvents, CameraProblemState } from './CameraProblemScreen.state.ts';

	let { state, onClose, onTryAgain, onSkip }: { state: CameraProblemState } & CameraProblemEvents = $props();
	const exam = $derived(state.header.run === 'exam');
	const inApp = $derived(!exam && inAppBrowser() !== undefined);
	// On a phone the way is the settings: its browser shows no camera icon to tap once the camera is refused.
	const touch = globalThis.matchMedia?.('(pointer: coarse)').matches ?? false;
</script>

{#snippet tryAgain()}<Button kind={exam ? 'second' : 'go'} icon="refresh-cw" label={t('btn.tryagain')} onclick={onTryAgain} />{/snippet}
{#snippet bao()}<Mascot use="camera-unavailable" line={t('s17.bubble')} />{/snippet}

<AppFrame>
	{#snippet top()}<SessionTop header={state.header} {onClose} />{/snippet}
	<CardScreen mascot={withBao(state.header) ? bao : undefined}>
		<CameraStep label={t('btn.skip')} {...skipWords(state.header)} main={exam} onskip={onSkip} row={state.problem === 'blocked' ? undefined : tryAgain}>
			{#if state.problem === 'refused'}
				<h2>{t('s17a.title')}</h2>
				{#if inApp}<InAppGuide {t} />{:else}<Facts items={[{ icon: 'globe', text: t(touch ? 's17b.msg.blocked' : 's17.web') }]} />{/if}
				{@render timer()}
				<Instruction icon="skip-forward" text={t('s17a.ins')} />
			{:else if state.problem === 'missing'}
				<h2>{t('s17b.title')}</h2>
				{#if inApp}<InAppGuide {t} />{:else}<p>{t(state.phone ? 's17b.msg.phone' : 's17b.msg')}</p>{/if}
				{@render timer()}
				<Instruction icon="skip-forward" text={t('s17b.ins')} />
			{:else if state.problem === 'in-use'}
				<h2>{t('s17c.title')}</h2>
				<p>{t('s17b.msg.inuse')}</p>
				{#if inApp}<InAppGuide {t} />{/if}
				{@render timer()}
				<Instruction icon="refresh-cw" text={t('s22.ins')} />
			{:else}
				<h2>{t('s17a.title')}</h2>
				{#if inApp}<InAppGuide {t} />{:else}<p>{t('s17b.msg.blocked')}</p>{/if}
				{@render timer()}
				<Instruction icon="skip-forward" text={t('cam.skiponly')} />
			{/if}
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
