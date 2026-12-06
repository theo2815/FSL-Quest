<script lang="ts">
	// SCR-02 Welcome (F-03, F-04; FR-01, FR-03, FR-125): "Start learning" as a guest is the big button; log in is second.
	import { t } from '#lib/data/text.svelte.ts';
	import AppFrame from '#lib/ui/AppFrame.svelte';
	import TopBar from '#lib/ui/TopBar.svelte';
	import CardScreen from '#lib/ui/CardScreen.svelte';
	import Mascot from '#lib/ui/Mascot.svelte';
	import Instruction from '#lib/ui/Instruction.svelte';
	import ActionRow from '#lib/ui/ActionRow.svelte';
	import Button from '#lib/ui/Button.svelte';
	import InlineStatus from '#lib/ui/InlineStatus.svelte';
	import type { WelcomeEvents, WelcomeState } from './WelcomeScreen.state.ts';

	let { state, onStart, onLogin }: { state: WelcomeState } & WelcomeEvents = $props();
</script>

<AppFrame>
	{#snippet top()}
		<TopBar title={t('brand')} chips={state.offline ? [{ status: 'offline', text: t('chip.offline') }] : []} />
	{/snippet}
	<CardScreen>
		{#snippet mascot()}<Mascot use="welcome" line={t('s02.bubble')} />{/snippet}
		<h2>{t('s02.title')}</h2>
		<p>{t('s02.lead')}</p>
		<Instruction icon="play" text={t('s02.ins')} />
		<ActionRow>
			<Button kind="go" icon="play" label={t('s02.guest')} onclick={onStart} />
			{#if onLogin}<Button kind="second" icon="log-in" label={t('btn.login')} off={state.offline} onclick={onLogin} />{/if}
		</ActionRow>
		{#if state.offline}
			<InlineStatus icon="wifi-off" tone="offline" status="needs-internet" text={t('s02.offline')} />
		{:else}
			<InlineStatus icon="smartphone" text={t('s02.guestnote')} />
		{/if}
	</CardScreen>
</AppFrame>

<style>
	h2 {
		margin: 0;
		font: var(--weight-body) var(--text-2xl) / var(--leading-tight) var(--font-display);
	}
	p {
		margin: 0;
	}
</style>
